package dev.southside.utils.notebot;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InterruptedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

// 移植自 packageClient（CC0）的 NBS 读取器。
public final class NbsSongReader {
    public static final long MAX_FILE_BYTES = 16L * 1024 * 1024;
    public static final int MAX_PLAYABLE_NOTES = 250_000;

    private static final int MAX_ENCODED_NOTES = 500_000;
    private static final int MAX_STRING_BYTES = 1024 * 1024;
    private static final int MAX_SONG_TICK = 10_000_000;
    private static final float MAX_TEMPO = 100.0f;

    private NbsSongReader() {
    }

    public static NbsSong read(Path file) throws IOException {
        long fileSize = Files.size(file);
        if (fileSize <= 0) {
            throw new IOException("NBS file is empty");
        }
        if (fileSize > MAX_FILE_BYTES) {
            throw new IOException("NBS file exceeds " + MAX_FILE_BYTES + " bytes");
        }

        try (InputStream input = new BufferedInputStream(Files.newInputStream(file))) {
            LittleEndianReader reader = new LittleEndianReader(input, MAX_FILE_BYTES);
            int firstShort = reader.readUnsignedShort();
            int version = 0;
            if (firstShort == 0) {
                version = reader.readByte() & 0xFF;
                if (version > 5) {
                    throw new IOException("Unsupported NBS version: " + version);
                }
                reader.readByte();
                if (version >= 3) reader.readUnsignedShort();
            }

            reader.readUnsignedShort();
            reader.skipString();
            reader.skipString();
            reader.skipString();
            reader.skipString();
            float tempo = reader.readUnsignedShort() / 100.0f;
            if (tempo <= 0.0f || tempo > MAX_TEMPO) {
                throw new IOException("Unsupported NBS tempo: " + tempo);
            }
            reader.readByte();
            reader.readByte();
            reader.readByte();
            reader.readInt();
            reader.readInt();
            reader.readInt();
            reader.readInt();
            reader.readInt();
            reader.skipString();

            if (version >= 4) {
                reader.readByte();
                reader.readByte();
                reader.readUnsignedShort();
            }

            List<NbsSong.Note> notes = new ArrayList<>();
            int tick = -1;
            int encodedNotes = 0;
            while (true) {
                int jumpTicks = reader.readUnsignedShort();
                if (jumpTicks == 0) break;
                tick += jumpTicks;
                if (tick > MAX_SONG_TICK) {
                    throw new IOException("NBS song exceeds tick limit " + MAX_SONG_TICK);
                }

                while (true) {
                    int jumpLayers = reader.readUnsignedShort();
                    if (jumpLayers == 0) break;
                    if (++encodedNotes > MAX_ENCODED_NOTES) {
                        throw new IOException("NBS file contains too many note events");
                    }

                    int instrument = reader.readByte() & 0xFF;
                    int key = reader.readByte() & 0xFF;
                    if (version >= 4) {
                        reader.readByte();
                        reader.readByte();
                        reader.readUnsignedShort();
                    }
                    int minecraftPitch = key - 33;
                    if (minecraftPitch < 0 || minecraftPitch > 24 || instrument > 15) continue;
                    if (notes.size() >= MAX_PLAYABLE_NOTES) {
                        throw new IOException(
                                "NBS file contains more than " + MAX_PLAYABLE_NOTES + " playable notes"
                        );
                    }
                    notes.add(new NbsSong.Note(tick, instrument, minecraftPitch));
                }
            }
            if (notes.isEmpty()) {
                throw new IOException("NBS file contains no supported notes");
            }
            return new NbsSong(notes, tempo);
        }
    }

    private static final class LittleEndianReader {
        private final InputStream input;
        private final long byteLimit;
        private long bytesRead;

        private LittleEndianReader(InputStream input, long byteLimit) {
            this.input = input;
            this.byteLimit = byteLimit;
        }

        private byte readByte() throws IOException {
            checkInterrupted();
            if (bytesRead >= byteLimit) throw new IOException("NBS read limit exceeded");
            int value = input.read();
            if (value < 0) throw new IOException("Unexpected EOF");
            bytesRead++;
            return (byte) value;
        }

        private int readUnsignedShort() throws IOException {
            int low = readByte() & 0xFF;
            int high = readByte() & 0xFF;
            return low | high << 8;
        }

        private int readInt() throws IOException {
            int b0 = readByte() & 0xFF;
            int b1 = readByte() & 0xFF;
            int b2 = readByte() & 0xFF;
            int b3 = readByte() & 0xFF;
            return b0 | b1 << 8 | b2 << 16 | b3 << 24;
        }

        private void skipString() throws IOException {
            int length = readInt();
            if (length < 0 || length > MAX_STRING_BYTES) {
                throw new IOException("Invalid NBS string length: " + length);
            }
            for (int i = 0; i < length; i++) readByte();
        }

        private void checkInterrupted() throws InterruptedIOException {
            if (Thread.currentThread().isInterrupted()) {
                throw new InterruptedIOException("NBS loading cancelled");
            }
        }
    }
}
