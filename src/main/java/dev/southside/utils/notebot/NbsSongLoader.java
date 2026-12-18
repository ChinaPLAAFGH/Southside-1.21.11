package dev.southside.utils.notebot;

import java.io.IOException;
import java.io.InterruptedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Stream;

// 文件 IO 留在后台；请求、取消和取结果均由客户端线程驱动，不回调模块状态。
public final class NbsSongLoader {
    private static final int MAX_PLAYLIST_FILES = 1024;
    private final ExecutorService executor = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "Southside-NoteBot-Loader");
        thread.setDaemon(true);
        return thread;
    });
    private Future<LoadedSong> pending;
    private Future<List<String>> playlist;

    public void refreshPlaylist(Path directory) {
        if (playlist != null) return;
        playlist = executor.submit(() -> {
            Files.createDirectories(directory);
            return listSongs(directory).stream().map(path -> path.getFileName().toString()).toList();
        });
    }

    public List<String> pollPlaylist() throws IOException {
        if (playlist == null || !playlist.isDone()) return null;
        Future<List<String>> completed = playlist;
        playlist = null;
        return await(completed);
    }

    // previousName 非空时选择下一首，否则按 requestedName 选择，留空取第一首。
    public void load(Path directory, String requestedName, String previousName) {
        cancel();
        pending = executor.submit(() -> read(directory, requestedName, previousName));
    }

    public LoadedSong poll() throws IOException {
        if (pending == null || !pending.isDone()) return null;
        Future<LoadedSong> completed = pending;
        pending = null;
        return await(completed);
    }

    private static <T> T await(Future<T> completed) throws IOException {
        try {
            return completed.get();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IOException("NBS loading interrupted", exception);
        } catch (ExecutionException exception) {
            if (exception.getCause() instanceof IOException failure) throw failure;
            throw new IOException("Failed to load NBS song", exception.getCause());
        }
    }

    public void cancel() {
        if (pending != null) pending.cancel(true);
        pending = null;
    }

    public static String normalizeName(String name) {
        String normalized = name == null ? "" : name.trim();
        if (!normalized.isEmpty() && !normalized.toLowerCase(Locale.ROOT).endsWith(".nbs")) {
            normalized += ".nbs";
        }
        return normalized;
    }

    private static LoadedSong read(Path directory, String requestedName, String previousName) throws IOException {
        Files.createDirectories(directory);
        List<Path> playlist = listSongs(directory);
        if (playlist.isEmpty()) throw new IOException("no .nbs files in " + directory);
        Path file = selectSong(playlist, requestedName, previousName);
        NbsSong song = NbsSongReader.read(file);
        BitSet keys = new BitSet();
        int inspected = 0;
        for (NbsSong.Note note : song.notes()) {
            if ((inspected++ & 4095) == 0 && Thread.currentThread().isInterrupted()) {
                throw new InterruptedIOException("NBS loading cancelled");
            }
            keys.set(note.key());
        }
        return new LoadedSong(file.getFileName().toString(), playlist.size(), song, keys.stream().boxed().toList());
    }

    private static List<Path> listSongs(Path directory) throws IOException {
        List<Path> songs;
        try (Stream<Path> stream = Files.list(directory)) {
            songs = stream.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".nbs"))
                    .limit(MAX_PLAYLIST_FILES + 1L)
                    .collect(java.util.stream.Collectors.toCollection(ArrayList::new));
        }
        if (songs.size() > MAX_PLAYLIST_FILES) {
            throw new IOException("playlist contains more than " + MAX_PLAYLIST_FILES + " files");
        }
        songs.sort(Comparator.comparing((Path path) -> path.getFileName().toString().toLowerCase(Locale.ROOT))
                .thenComparing(path -> path.getFileName().toString()));
        return songs;
    }

    private static Path selectSong(List<Path> playlist, String requestedName, String previousName) throws IOException {
        if (previousName != null) {
            for (int i = 0; i < playlist.size(); i++) {
                if (playlist.get(i).getFileName().toString().equals(previousName)) {
                    return playlist.get((i + 1) % playlist.size());
                }
            }
            return playlist.getFirst();
        }
        if (requestedName.isEmpty()) return playlist.getFirst();
        for (Path file : playlist) {
            if (file.getFileName().toString().equalsIgnoreCase(requestedName)) return file;
        }
        throw new IOException("song not found: " + requestedName);
    }

    public record LoadedSong(String name, int playlistSize, NbsSong song, List<Integer> neededKeys) {
        public LoadedSong {
            neededKeys = List.copyOf(neededKeys);
        }
    }
}
