package dev.southside.music;

import cc.polyfrost.oneconfig.renderer.asset.Image;
import dev.southside.Southside;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 封面缓存。网易云图片加 ?param=尺寸 取缩略图，下载到临时目录后交给 NanoVG 的文件加载。
 */
public final class ImageCache {
    private static final int COVER_SIZE = 512;
    private static final int THUMB_SIZE = 96;

    private static final ConcurrentHashMap<String, Image> CACHE = new ConcurrentHashMap<>();
    private static final Set<String> PENDING = ConcurrentHashMap.newKeySet();
    private static final Set<String> FAILED = ConcurrentHashMap.newKeySet();
    private static final Path CACHE_DIR = Path.of(System.getProperty("java.io.tmpdir"), "southside-covers");
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(8))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();
    private static final ExecutorService EXECUTOR = Executors.newFixedThreadPool(3, task -> {
        Thread thread = new Thread(task, "Southside-MusicCover");
        thread.setDaemon(true);
        return thread;
    });

    private ImageCache() {}

    /** 大封面，未就绪时返回 null 并触发下载 */
    public static Image cover(String url) {
        return image(url, COVER_SIZE);
    }

    /** 列表缩略图 */
    public static Image thumbnail(String url) {
        return image(url, THUMB_SIZE);
    }

    private static Image image(String url, int size) {
        if (url == null || url.isBlank()) return null;
        String key = url + "#" + size;
        Image cached = CACHE.get(key);
        if (cached != null) return cached;
        if (FAILED.contains(key) || !PENDING.add(key)) return null;

        download(url, size).whenComplete((path, err) -> {
            PENDING.remove(key);
            if (err == null && path != null) {
                CACHE.put(key, new Image(path.toString()));
            } else {
                FAILED.add(key);
            }
        });
        return CACHE.get(key);
    }

    private static CompletableFuture<Path> download(String url, int size) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                HttpRequest request = HttpRequest.newBuilder(sized(url, size))
                        .timeout(Duration.ofSeconds(10))
                        .header("User-Agent", "Mozilla/5.0 Southside/1.0")
                        .header("Referer", "https://music.163.com/")
                        .GET()
                        .build();
                HttpResponse<byte[]> response = HTTP.send(request, HttpResponse.BodyHandlers.ofByteArray());
                if (response.statusCode() / 100 != 2 || response.body().length == 0) return null;
                Files.createDirectories(CACHE_DIR);
                Path file = CACHE_DIR.resolve(hash(url) + "-" + size + ".img");
                Files.write(file, response.body());
                return file;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return null;
            } catch (Exception e) {
                Southside.LOGGER.debug("Cover download failed: {}", e.getMessage());
                return null;
            }
        }, EXECUTOR);
    }

    private static URI sized(String url, int size) {
        URI uri = URI.create(url);
        String host = uri.getHost();
        String query = uri.getRawQuery();
        if (host != null && host.toLowerCase(Locale.ROOT).endsWith(".music.126.net")
                && (query == null || !query.contains("param="))) {
            return URI.create(url + (query == null ? "?" : "&") + "param=" + size + "y" + size);
        }
        return uri;
    }

    private static String hash(String input) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(input.getBytes());
            StringBuilder out = new StringBuilder();
            for (int i = 0; i < 8; i++) out.append(String.format("%02x", digest[i]));
            return out.toString();
        } catch (Exception e) {
            return Integer.toHexString(input.hashCode());
        }
    }
}
