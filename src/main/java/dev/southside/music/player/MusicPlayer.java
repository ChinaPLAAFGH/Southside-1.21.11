package dev.southside.music.player;

import dev.southside.Southside;
import javazoom.jl.decoder.Bitstream;
import javazoom.jl.decoder.Decoder;
import javazoom.jl.decoder.Header;
import javazoom.jl.decoder.SampleBuffer;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.AL11;
import org.lwjgl.system.MemoryUtil;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.ShortBuffer;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/**
 * 320k MP3 流式播放器。JLayer 逐帧解码，输出走 Minecraft 已经打开的 OpenAL 设备。
 * <p>
 * 不用 JavaSound：在部分 Windows 机器上 DirectSound 的 SourceDataLine.open() 每次要阻塞 60 秒以上，
 * 表现就是一直转圈。OpenAL 设备由游戏常驻持有，建一个 source 即可出声。
 * <p>
 * 所有 AL 调用都在播放线程里做；UI 线程只改标志位（暂停、音量、seek），播放线程每 10ms 应用一次。
 */
public final class MusicPlayer {
    public static final MusicPlayer INSTANCE = new MusicPlayer();

    public enum State { IDLE, LOADING, PLAYING, PAUSED, ERROR }

    /** 每个 AL buffer 装的 MP3 帧数，48kHz 下约 190ms */
    private static final int FRAMES_PER_BUFFER = 8;
    /** 队列里的 buffer 数，总计约 1.5 秒缓冲 */
    private static final int BUFFER_COUNT = 8;
    /** JLayer 单帧最多输出 2 声道 x 1152 个样本 */
    private static final int MAX_FRAME_SHORTS = 2 * 1152;

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    private final AtomicLong requestSeq = new AtomicLong();
    private volatile Playback playback;
    private volatile State state = State.IDLE;
    private volatile String error;
    private volatile float volume = 0.8f;
    private volatile Consumer<String> endCallback;

    private MusicPlayer() {}

    public void setEndCallback(Consumer<String> callback) {
        this.endCallback = callback;
    }

    public void setVolume(float vol) {
        this.volume = Math.max(0f, Math.min(1f, vol));
    }

    public void play(String songId, String url) {
        stopInternal();
        long request = requestSeq.incrementAndGet();
        Playback next = new Playback(songId, url, request);
        playback = next;
        state = State.LOADING;
        error = null;
        next.thread.start();
    }

    public void pause() {
        Playback current = playback;
        if (current == null || state != State.PLAYING) return;
        current.paused = true;
        state = State.PAUSED;
    }

    public void resume() {
        Playback current = playback;
        if (current == null || state != State.PAUSED) return;
        current.paused = false;
        state = State.PLAYING;
    }

    public void togglePause() {
        if (state == State.PAUSED) resume();
        else pause();
    }

    public void stop() {
        stopInternal();
        state = State.IDLE;
    }

    public void fail(String songId, String reason) {
        Southside.LOGGER.warn("Song {} failed: {}", songId, reason);
        stopInternal();
        error = reason;
        state = State.ERROR;
    }

    /** 跳到目标毫秒，播放线程下一轮处理（向前跳过帧，向后重新请求流） */
    public void seek(long ms) {
        Playback current = playback;
        if (current == null || current.frameMs <= 0f) return;
        current.seekTarget = Math.max(0L, ms);
    }

    public long getPositionMs() {
        Playback current = playback;
        return current == null ? 0L : current.positionMs;
    }

    public long getDurationMs() {
        Playback current = playback;
        return current == null ? 0L : current.durationMs;
    }

    public String getCurrentId() {
        Playback current = playback;
        return current == null ? null : current.songId;
    }

    public State getState() {
        return state;
    }

    public String getError() {
        return error;
    }

    private void stopInternal() {
        requestSeq.incrementAndGet();
        Playback current = playback;
        playback = null;
        if (current != null) current.close();
    }

    private void runPlayback(Playback pb) {
        Stream stream = null;
        int source = 0;
        int[] buffers = new int[BUFFER_COUNT];
        ShortBuffer pcm = MemoryUtil.memAllocShort(FRAMES_PER_BUFFER * MAX_FRAME_SHORTS);
        try {
            stream = Stream.open(pb.url, 0L);
            Southside.LOGGER.info("Music stream opened: {}", pb.songId);
            long audioStart = stream.bitstream.header_pos();

            // 先解出第一块，才知道采样率和声道
            int frames = stream.decode(pcm, FRAMES_PER_BUFFER);
            if (frames == 0 || pb.stopped) return;
            int rate = stream.decoder.getOutputFrequency();
            int format = stream.decoder.getOutputChannels() == 1 ? AL10.AL_FORMAT_MONO16 : AL10.AL_FORMAT_STEREO16;
            pb.frameMs = stream.frameMs;
            if (stream.length > 0 && stream.bitrate > 0) {
                pb.durationMs = (stream.length - audioStart) * 8000L / stream.bitrate;
            }

            AL10.alGetError();
            source = AL10.alGenSources();
            AL10.alGenBuffers(buffers);
            if (AL10.alGetError() != AL10.AL_NO_ERROR || !AL10.alIsSource(source)) {
                failIfCurrent(pb, "OpenAL unavailable");
                return;
            }
            AL10.alSourcei(source, AL10.AL_SOURCE_RELATIVE, AL10.AL_TRUE);
            AL10.alSource3f(source, AL10.AL_POSITION, 0f, 0f, 0f);
            AL10.alSourcef(source, AL10.AL_ROLLOFF_FACTOR, 0f);

            ArrayDeque<Integer> free = new ArrayDeque<>();
            for (int buffer : buffers) free.add(buffer);
            ArrayDeque<Long> queuedMs = new ArrayDeque<>();
            long baseMs = 0L;
            float appliedGain = -1f;

            // 第一块已经解好，直接入队
            queue(source, free.poll(), format, pcm, rate);
            queuedMs.add((long) (frames * pb.frameMs));
            Southside.LOGGER.info("Music playback started: {} Hz", rate);

            boolean eof = false;
            boolean started = false;
            while (!pb.stopped) {
                // 音量
                float gain = volume;
                if (gain != appliedGain) {
                    AL10.alSourcef(source, AL10.AL_GAIN, gain * gain);
                    appliedGain = gain;
                }

                // seek：清空队列，向后跳就重新请求流，向前跳就丢帧
                long target = pb.seekTarget;
                if (target >= 0L) {
                    pb.seekTarget = -1L;
                    AL10.alSourceStop(source);
                    AL10.alSourcei(source, AL10.AL_BUFFER, 0);
                    free.clear();
                    for (int buffer : buffers) free.add(buffer);
                    queuedMs.clear();
                    started = false;
                    eof = false;
                    long targetFrame = (long) (target / pb.frameMs);
                    if (targetFrame < stream.framesRead) {
                        stream.close();
                        long byteOffset = stream.bitrate > 0 ? audioStart + target * stream.bitrate / 8000L : 0L;
                        stream = Stream.open(pb.url, byteOffset);
                        stream.framesRead = byteOffset > 0 ? targetFrame : 0L;
                    }
                    while (!pb.stopped && stream.framesRead < targetFrame && stream.skip()) { }
                    baseMs = (long) (stream.framesRead * pb.frameMs);
                    pb.positionMs = baseMs;
                    continue;
                }

                // 回收播完的 buffer
                int processed = AL10.alGetSourcei(source, AL10.AL_BUFFERS_PROCESSED);
                while (processed-- > 0) {
                    free.add(AL10.alSourceUnqueueBuffers(source));
                    Long done = queuedMs.poll();
                    if (done != null) baseMs += done;
                }

                // 填满队列
                while (!eof && !free.isEmpty() && !pb.stopped && pb.seekTarget < 0L) {
                    frames = stream.decode(pcm, FRAMES_PER_BUFFER);
                    if (frames == 0) {
                        eof = true;
                        break;
                    }
                    queue(source, free.poll(), format, pcm, rate);
                    queuedMs.add((long) (frames * pb.frameMs));
                }

                // 播放/暂停
                int sourceState = AL10.alGetSourcei(source, AL10.AL_SOURCE_STATE);
                if (pb.paused) {
                    if (sourceState == AL10.AL_PLAYING) AL10.alSourcePause(source);
                } else if (sourceState != AL10.AL_PLAYING && !queuedMs.isEmpty()) {
                    // 首次启动，或者缓冲耗尽后恢复
                    AL10.alSourcePlay(source);
                    if (!started) {
                        started = true;
                        state = State.PLAYING;
                    }
                }

                float offset = AL10.alGetSourcef(source, AL11.AL_SEC_OFFSET);
                pb.positionMs = baseMs + (long) (offset * 1000f);

                if (eof && queuedMs.isEmpty()) break;
                Thread.sleep(10L);
            }

            if (!pb.stopped && pb.request == requestSeq.get()) {
                state = State.IDLE;
                Consumer<String> callback = endCallback;
                if (callback != null) callback.accept(pb.songId);
            }
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            Southside.LOGGER.warn("Playback failed for {}", pb.songId, e);
            failIfCurrent(pb, e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
        } finally {
            if (source != 0) {
                AL10.alSourceStop(source);
                AL10.alSourcei(source, AL10.AL_BUFFER, 0);
                AL10.alDeleteSources(source);
                AL10.alDeleteBuffers(buffers);
            }
            MemoryUtil.memFree(pcm);
            if (stream != null) stream.close();
        }
    }

    private static void queue(int source, int buffer, int format, ShortBuffer pcm, int rate) {
        AL10.alBufferData(buffer, format, pcm, rate);
        AL10.alSourceQueueBuffers(source, buffer);
    }

    private void failIfCurrent(Playback pb, String reason) {
        if (pb.stopped || pb.request != requestSeq.get()) return;
        Southside.LOGGER.warn("Playback failed for {}: {}", pb.songId, reason);
        error = reason;
        state = State.ERROR;
    }

    /** 一条 HTTP MP3 流加解码器 */
    private static final class Stream {
        final InputStream body;
        final Bitstream bitstream;
        final Decoder decoder = new Decoder();
        final long length;
        int bitrate;
        float frameMs;
        long framesRead;

        private Stream(InputStream body, long length) {
            this.body = body;
            this.bitstream = new Bitstream(new BufferedInputStream(body, 64 * 1024));
            this.length = length;
        }

        static Stream open(String url, long offset) throws IOException, InterruptedException {
            HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(20))
                    .header("User-Agent", "Mozilla/5.0 Southside/1.0")
                    .header("Referer", "https://music.163.com/")
                    .GET();
            if (offset > 0) request.header("Range", "bytes=" + offset + "-");
            HttpResponse<InputStream> response = HTTP.send(request.build(), HttpResponse.BodyHandlers.ofInputStream());
            if (response.statusCode() / 100 != 2) {
                response.body().close();
                throw new IOException("HTTP " + response.statusCode());
            }
            long length = response.headers().firstValueAsLong("content-length").orElse(-1L);
            return new Stream(response.body(), offset > 0 || length < 0 ? -1L : length);
        }

        /** 解码最多 maxFrames 帧到 pcm（会先 clear），返回实际帧数，0 表示结束 */
        int decode(ShortBuffer pcm, int maxFrames) throws Exception {
            pcm.clear();
            int frames = 0;
            while (frames < maxFrames) {
                Header header = bitstream.readFrame();
                if (header == null) break;
                note(header);
                SampleBuffer samples = (SampleBuffer) decoder.decodeFrame(header, bitstream);
                bitstream.closeFrame();
                int count = samples.getBufferLength();
                if (count > pcm.remaining()) break;
                pcm.put(samples.getBuffer(), 0, count);
                frames++;
                framesRead++;
            }
            pcm.flip();
            return frames;
        }

        /** 跳过一帧不解码 */
        boolean skip() throws Exception {
            Header header = bitstream.readFrame();
            if (header == null) return false;
            note(header);
            bitstream.closeFrame();
            framesRead++;
            return true;
        }

        private void note(Header header) {
            if (frameMs <= 0f) frameMs = header.ms_per_frame();
            if (bitrate <= 0) bitrate = header.bitrate();
        }

        void close() {
            try {
                bitstream.close();
            } catch (Exception ignored) {
            }
            try {
                body.close();
            } catch (Exception ignored) {
            }
        }
    }

    private final class Playback {
        final String songId;
        final String url;
        final long request;
        final Thread thread;
        volatile boolean stopped;
        volatile boolean paused;
        volatile long positionMs;
        volatile long durationMs;
        volatile float frameMs;
        volatile long seekTarget = -1L;

        Playback(String songId, String url, long request) {
            this.songId = songId;
            this.url = url;
            this.request = request;
            this.thread = new Thread(() -> runPlayback(this), "Southside-MusicPlayer");
            this.thread.setDaemon(true);
        }

        void close() {
            stopped = true;
            thread.interrupt();
        }
    }
}
