package dev.southside.music;

import dev.southside.Southside;
import dev.southside.music.netease.NeteaseClient;
import dev.southside.music.player.MusicPlayer;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 播放控制：队列、搜索、随机/循环、音量，以及网易云二维码登录。
 * 行为对齐 package 客户端的 MusicController，数据走直连官方接口。
 */
public final class MusicController {
    public enum LoadState { IDLE, LOADING, ERROR }

    public enum LoginState { OFF, LOADING, WAIT_SCAN, WAIT_CONFIRM, EXPIRED, LOGGED_IN }

    private static final MusicController INSTANCE = new MusicController();
    private static final String DEFAULT_PLAYLIST = "3778678";
    private static final int PAGE_SIZE = 50;

    public static MusicController get() {
        return INSTANCE;
    }

    private final NeteaseClient client = new NeteaseClient();
    private final AtomicLong playRequest = new AtomicLong();
    private final AtomicBoolean defaultLoaded = new AtomicBoolean();

    private volatile List<NeteaseClient.Song> results = List.of();
    private volatile String keywords = "";
    private volatile LoadState state = LoadState.IDLE;
    private volatile String error;
    private volatile boolean loadingMore;
    private volatile boolean hasMore;
    private volatile String loadMoreError;
    private long listRequest;
    private int nextOffset;
    private String activeQuery;
    private CompletableFuture<List<String>> playlistIds;
    private volatile int currentIndex = -1;
    private volatile String resolvingSongId;

    public volatile boolean shuffle;
    public volatile boolean loop;
    public volatile int volume = 80;

    public volatile LoginState loginState = LoginState.OFF;
    public volatile String nickname;
    public volatile String avatarUrl;
    public volatile String qrKey;
    private volatile boolean polling;

    private MusicController() {
        MusicPlayer.INSTANCE.setEndCallback(this::onSongEnd);
    }

    public LoadState getState() { return state; }
    public String getError() { return error; }
    public String getKeywords() { return keywords; }
    public List<NeteaseClient.Song> getResults() { return results; }
    public int getCurrentIndex() { return currentIndex; }
    public boolean isLoadingMore() { return loadingMore; }
    public boolean hasMore() { return hasMore; }
    public String getLoadMoreError() { return loadMoreError; }

    public synchronized NeteaseClient.Song getCurrentSong() {
        List<NeteaseClient.Song> songs = results;
        int index = currentIndex;
        return index >= 0 && index < songs.size() ? songs.get(index) : null;
    }

    /** 首次打开页面时加载默认热歌榜 */
    public synchronized void ensureLoaded() {
        if (!defaultLoaded.compareAndSet(false, true)) return;
        if (results.isEmpty()) loadPlaylist();
    }

    public synchronized void loadPlaylist() {
        beginLoading(null);
    }

    public synchronized void search(String query) {
        String trimmed = query.trim();
        beginLoading(trimmed.isEmpty() ? null : trimmed);
    }

    private void beginLoading(String query) {
        defaultLoaded.set(true);
        listRequest++;
        activeQuery = query;
        keywords = query == null ? "" : query;
        playlistIds = null;
        results = List.of();
        currentIndex = -1;
        playRequest.incrementAndGet();
        resolvingSongId = null;
        nextOffset = 0;
        hasMore = false;
        loadingMore = false;
        loadMoreError = null;
        state = LoadState.LOADING;
        error = null;
        requestPage();
    }

    public synchronized void loadMore() {
        if (state != LoadState.IDLE || loadingMore || !hasMore || loadMoreError != null) return;
        loadingMore = true;
        requestPage();
    }

    public synchronized void retryLoading() {
        if (state == LoadState.ERROR) beginLoading(activeQuery);
        else if (loadMoreError != null) {
            loadMoreError = null;
            loadMore();
        }
    }

    private void requestPage() {
        long request = listRequest;
        int offset = nextOffset;
        try {
            CompletableFuture<NeteaseClient.SongPage> future;
            if (activeQuery == null) {
                if (playlistIds == null) playlistIds = client.playlistTrackIds(DEFAULT_PLAYLIST);
                future = playlistIds.thenCompose(ids -> client.playlistTracks(ids, offset, PAGE_SIZE));
            } else {
                future = client.search(activeQuery, offset, PAGE_SIZE);
            }
            future.whenComplete((page, failure) -> completePage(request, offset, page, failure));
        } catch (RuntimeException failure) {
            completePage(request, offset, null, failure);
        }
    }

    public void setKeywords(String value) {
        this.keywords = value;
    }

    private synchronized void completePage(long request, int offset, NeteaseClient.SongPage page, Throwable failure) {
        if (request != listRequest) return;
        if (failure != null) {
            String message = messageOf(failure);
            if (loadingMore) loadMoreError = message;
            else {
                error = message;
                state = LoadState.ERROR;
            }
            loadingMore = false;
            Southside.LOGGER.warn("Music list request failed: {}", message);
            return;
        }
        LinkedHashMap<String, NeteaseClient.Song> songs = new LinkedHashMap<>();
        for (NeteaseClient.Song song : results) songs.put(song.id(), song);
        for (NeteaseClient.Song song : page.songs()) songs.putIfAbsent(song.id(), song);
        results = List.copyOf(songs.values());
        nextOffset = page.nextOffset();
        hasMore = page.hasMore() && nextOffset > offset;
        state = LoadState.IDLE;
        loadingMore = false;
    }

    public synchronized void playIndex(int index) {
        List<NeteaseClient.Song> songs = results;
        if (index < 0 || index >= songs.size()) return;
        currentIndex = index;
        playSong(songs.get(index));
    }

    public void playSong(NeteaseClient.Song song) {
        long request = playRequest.incrementAndGet();
        resolvingSongId = song.id();
        MusicPlayer.INSTANCE.setVolume(volume / 100f);
        client.songUrl(song.id()).whenComplete((url, err) -> {
            if (request != playRequest.get()) return;
            resolvingSongId = null;
            Southside.LOGGER.info("Music stream lookup for {}: {}", song.title(),
                    err != null ? messageOf(err) : url);
            if (err != null || url == null || url.isBlank()) {
                String reason = err == null ? "No playable audio stream"
                        : "Stream lookup failed: " + messageOf(err);
                MusicPlayer.INSTANCE.fail(song.id(), reason);
                Southside.LOGGER.warn("Music stream unavailable for {}: {}", song.title(), reason);
                return;
            }
            MusicPlayer.INSTANCE.play(song.id(), url);
        });
    }

    public boolean isLoadingSong(String songId) {
        if (songId == null) return false;
        if (songId.equals(resolvingSongId)) return true;
        MusicPlayer player = MusicPlayer.INSTANCE;
        return player.getState() == MusicPlayer.State.LOADING && songId.equals(player.getCurrentId());
    }

    public synchronized void playNext() {
        List<NeteaseClient.Song> songs = results;
        if (songs.isEmpty()) return;
        if (shuffle) {
            currentIndex = (int) (Math.random() * songs.size());
        } else {
            currentIndex = (currentIndex + 1) % songs.size();
        }
        playSong(songs.get(currentIndex));
    }

    public synchronized void playPrev() {
        List<NeteaseClient.Song> songs = results;
        if (songs.isEmpty()) return;
        currentIndex = currentIndex <= 0 ? songs.size() - 1 : currentIndex - 1;
        playSong(songs.get(currentIndex));
    }

    public void togglePause() {
        MusicPlayer.INSTANCE.togglePause();
    }

    private void onSongEnd(String songId) {
        if (loop) {
            NeteaseClient.Song current = getCurrentSong();
            if (current != null) {
                playSong(current);
                return;
            }
        }
        playNext();
    }

    public void openLogin() {
        loginState = LoginState.LOADING;
        nickname = null;
        avatarUrl = null;
        qrKey = null;
        client.qrKey().whenComplete((key, err) -> {
            if (err != null || key == null || key.isBlank()) {
                if (loginState == LoginState.LOADING) loginState = LoginState.EXPIRED;
                return;
            }
            qrKey = key;
            if (loginState == LoginState.LOADING) loginState = LoginState.WAIT_SCAN;
            startPolling();
        });
    }

    public void closeLogin() {
        loginState = LoginState.OFF;
        qrKey = null;
    }

    public void logout() {
        client.logout();
        nickname = null;
        avatarUrl = null;
        loginState = LoginState.OFF;
    }

    private void startPolling() {
        if (polling) return;
        polling = true;
        Thread thread = new Thread(() -> {
            try {
                while (polling && qrKey != null) {
                    Thread.sleep(2500);
                    String key = qrKey;
                    if (key == null) break;
                    NeteaseClient.QrCheck check = client.qrCheck(key).exceptionally(e -> null).join();
                    if (check == null) continue;
                    switch (check.code()) {
                        case 800 -> {
                            loginState = LoginState.EXPIRED;
                            return;
                        }
                        case 801 -> loginState = LoginState.WAIT_SCAN;
                        case 802 -> loginState = LoginState.WAIT_CONFIRM;
                        case 803 -> {
                            client.account().thenAccept(account -> {
                                if (account != null) {
                                    nickname = account.nickname();
                                    avatarUrl = account.avatarUrl();
                                }
                                loginState = LoginState.LOGGED_IN;
                                qrKey = null;
                            });
                            return;
                        }
                        default -> {}
                    }
                }
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            } finally {
                polling = false;
            }
        }, "Southside-MusicQR");
        thread.setDaemon(true);
        thread.start();
    }

    public synchronized void close() {
        listRequest++;
        playlistIds = null;
        activeQuery = null;
        defaultLoaded.set(false);
        nextOffset = 0;
        hasMore = false;
        loadingMore = false;
        loadMoreError = null;
        error = null;
        playRequest.incrementAndGet();
        resolvingSongId = null;
        polling = false;
        qrKey = null;
        MusicPlayer.INSTANCE.stop();
        results = List.of();
        currentIndex = -1;
        state = LoadState.IDLE;
    }

    private static String messageOf(Throwable failure) {
        Throwable cause = failure.getCause() == null ? failure : failure.getCause();
        String message = cause.getMessage();
        return message == null || message.isBlank() ? cause.getClass().getSimpleName() : message;
    }
}
