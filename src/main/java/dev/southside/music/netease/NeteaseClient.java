package dev.southside.music.netease;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.zip.GZIPInputStream;

/**
 * 网易云音乐客户端，直连官方接口（weapi/eapi），不使用任何第三方代理。
 * 协议与端点参照 Netodia 的实现。
 */
public final class NeteaseClient {
    private static final String WEAPI_BASE = "https://music.163.com";
    private static final String EAPI_BASE = "https://interface3.music.163.com";
    private static final String USER_AGENT = "NeteaseMusic 9.0.90/5038 (iPhone; iOS 16.2; zh_CN)";
    private static final String APPVER = "9.5.61";
    private static final String OSVER = "12";
    private static final Gson GSON = new Gson();

    private final HttpClient http;
    private final String deviceId;
    private final Map<String, String> cookies = Collections.synchronizedMap(new LinkedHashMap<>());

    public NeteaseClient() {
        this.http = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
        this.deviceId = generateDeviceId();
    }

    private static String generateDeviceId() {
        byte[] random = new byte[26];
        new Random().nextBytes(random);
        return NeteaseCrypto.hex(random, true);
    }

    public record Song(String id, String title, String artist, String coverUrl, long durationMs) {}

    public record SongPage(List<Song> songs, int nextOffset, boolean hasMore) {}

    public record QrCheck(int code) {}

    public record Account(String nickname, String avatarUrl) {}

    /** 搜索歌曲，eapi /api/cloudsearch/pc */
    public CompletableFuture<SongPage> search(String keywords, int offset, int limit) {
        JsonObject data = new JsonObject();
        data.addProperty("s", keywords);
        data.addProperty("type", 1);
        data.addProperty("limit", limit);
        data.addProperty("offset", offset);
        data.addProperty("total", true);

        return requestEapi("/api/cloudsearch/pc", data).thenCompose(body -> {
            JsonObject result = body.getAsJsonObject("result");
            JsonArray songs = result == null ? null : result.getAsJsonArray("songs");
            if (songs == null || songs.isEmpty()) {
                return CompletableFuture.completedFuture(new SongPage(List.of(), offset, false));
            }
            int received = Math.min(songs.size(), limit);
            int nextOffset = offset + received;
            boolean hasMore = result.has("songCount") && !result.get("songCount").isJsonNull()
                    ? nextOffset < result.get("songCount").getAsInt()
                    : result.has("hasMore") && !result.get("hasMore").isJsonNull()
                    ? result.get("hasMore").getAsBoolean() : received == limit;
            List<Song> summaries = parseSongs(songs, limit);
            return songDetails(summaries, limit).exceptionally(failure -> summaries)
                    .thenApply(details -> new SongPage(details, nextOffset, hasMore));
        });
    }

    /** 歌单详情，eapi /api/v6/playlist/detail */
    public CompletableFuture<List<String>> playlistTrackIds(String playlistId) {
        JsonObject data = new JsonObject();
        data.addProperty("id", Long.parseLong(playlistId));
        data.addProperty("n", 0);
        data.addProperty("s", 0);

        return requestEapi("/api/v6/playlist/detail", data).thenApply(body -> {
            JsonObject playlist = body.getAsJsonObject("playlist");
            JsonArray trackIds = playlist == null ? null : playlist.getAsJsonArray("trackIds");
            if (trackIds == null || trackIds.isEmpty()) {
                return List.of();
            }
            List<String> ids = new ArrayList<>();
            for (JsonElement e : trackIds) {
                JsonObject id = e.getAsJsonObject();
                if (id.has("id")) {
                    ids.add(id.get("id").getAsString());
                }
            }
            return List.copyOf(ids);
        });
    }

    /** 使用同一次歌单详情返回的 ID 分页，避免每页重新获取整个歌单。 */
    public CompletableFuture<SongPage> playlistTracks(List<String> trackIds, int offset, int limit) {
        int start = Math.min(offset, trackIds.size());
        int end = Math.min(start + limit, trackIds.size());
        List<Song> summaries = trackIds.subList(start, end).stream()
                .map(id -> new Song(id, "", "", null, 0)).toList();
        return songDetails(summaries, limit)
                .thenApply(songs -> new SongPage(songs, end, end < trackIds.size()));
    }

    /** 批量补齐歌曲详情，weapi /api/v3/song/detail */
    private CompletableFuture<List<Song>> songDetails(List<Song> summaries, int limit) {
        if (summaries.isEmpty()) {
            return CompletableFuture.completedFuture(List.of());
        }
        JsonArray ids = new JsonArray();
        for (Song song : summaries) {
            JsonObject id = new JsonObject();
            id.addProperty("id", Long.parseLong(song.id()));
            ids.add(id);
        }
        JsonObject data = new JsonObject();
        data.addProperty("c", GSON.toJson(ids));

        return requestWeapi("/api/v3/song/detail", data).thenApply(body -> {
            JsonArray details = body.getAsJsonArray("songs");
            if (details == null) throw new IllegalStateException("Missing song details");
            return parseSongs(details, limit);
        });
    }

    /** 二维码登录 key，eapi /api/login/qrcode/unikey */
    public CompletableFuture<String> qrKey() {
        JsonObject data = new JsonObject();
        data.addProperty("type", 3);
        return requestEapi("/api/login/qrcode/unikey", data).thenApply(body -> {
            if (!body.has("unikey") || body.get("unikey").isJsonNull()) return null;
            return body.get("unikey").getAsString();
        });
    }

    /**
     * 轮询扫码状态，eapi /api/login/qrcode/client/login。
     * 800 过期，801 等待扫码，802 已扫待确认，803 已登录（cookie 由 set-cookie 写入）。
     */
    public CompletableFuture<QrCheck> qrCheck(String key) {
        JsonObject data = new JsonObject();
        data.addProperty("key", key);
        data.addProperty("type", 3);
        return requestEapiLenient("/api/login/qrcode/client/login", data)
                .thenApply(body -> new QrCheck(body.has("code") ? body.get("code").getAsInt() : -1));
    }

    /** 当前登录账号，weapi /api/nuser/account/get */
    public CompletableFuture<Account> account() {
        return requestWeapi("/api/nuser/account/get", new JsonObject()).thenApply(body -> {
            if (!body.has("profile") || body.get("profile").isJsonNull()) return null;
            JsonObject profile = body.getAsJsonObject("profile");
            String nick = profile.has("nickname") && !profile.get("nickname").isJsonNull()
                    ? profile.get("nickname").getAsString() : "User";
            String avatar = profile.has("avatarUrl") && !profile.get("avatarUrl").isJsonNull()
                    ? profile.get("avatarUrl").getAsString() : null;
            return new Account(nick, avatar);
        });
    }

    /** 退出登录，weapi /api/logout */
    public void logout() {
        requestWeapi("/api/logout", new JsonObject()).whenComplete((body, err) -> cookies.clear());
    }

    /** 播放地址，weapi /api/song/enhance/player/url，320k MP3 */
    public CompletableFuture<String> songUrl(String songId) {
        JsonObject data = new JsonObject();
        data.addProperty("ids", "[" + songId + "]");
        data.addProperty("br", 320000);

        return requestWeapi("/api/song/enhance/player/url", data).thenApply(body -> {
            JsonArray arr = body.getAsJsonArray("data");
            if (arr == null || arr.isEmpty()) return null;
            JsonElement url = arr.get(0).getAsJsonObject().get("url");
            if (url == null || url.isJsonNull()) return null;
            String value = url.getAsString();
            return value.isBlank() ? null : value;
        });
    }

    private CompletableFuture<JsonObject> requestWeapi(String path, JsonObject data) {
        data.addProperty("csrf_token", cookies.getOrDefault("__csrf", ""));
        String json = GSON.toJson(data);
        Map<String, String> form = NeteaseCrypto.weapi(json);
        return postForm(WEAPI_BASE + path.replace("/api/", "/weapi/"), form).thenApply(this::parseObject);
    }

    private CompletableFuture<JsonObject> requestEapi(String path, JsonObject data) {
        return sendEapi(path, data).thenApply(this::parseObject);
    }

    /** 与 requestEapi 相同，但保留 800-803 这类业务状态码 */
    private CompletableFuture<JsonObject> requestEapiLenient(String path, JsonObject data) {
        return sendEapi(path, data).thenApply(body -> {
            JsonObject root = GSON.fromJson(body, JsonObject.class);
            if (root == null) throw new IllegalStateException("Empty response");
            return root;
        });
    }

    private CompletableFuture<String> sendEapi(String path, JsonObject data) {
        data.add("header", eapiHeader());
        String json = GSON.toJson(data);
        Map<String, String> form = NeteaseCrypto.eapi(path, json);
        return postForm("https://interfacepc.music.163.com" + path.replace("/api/", "/eapi/"), form);
    }

    private JsonObject eapiHeader() {
        JsonObject header = new JsonObject();
        header.addProperty("os", "pc");
        header.addProperty("appver", APPVER);
        header.addProperty("osver", OSVER);
        header.addProperty("deviceId", deviceId);
        header.addProperty("channel", "netease");
        header.addProperty("__csrf", cookies.getOrDefault("__csrf", ""));
        header.addProperty("versioncode", "140");
        header.addProperty("mobilename", "");
        header.addProperty("buildver", String.valueOf(System.currentTimeMillis() / 1000));
        header.addProperty("resolution", "1920x1080");
        String musicU = cookies.get("MUSIC_U");
        if (musicU != null && !musicU.isBlank()) {
            header.addProperty("MUSIC_U", musicU);
        }
        return header;
    }

    private JsonObject parseObject(String body) {
        JsonObject root = GSON.fromJson(body, JsonObject.class);
        if (root == null) throw new IllegalStateException("Empty response");
        int code = root.has("code") ? root.get("code").getAsInt() : 200;
        if (code != 200) {
            throw new IllegalStateException("API code " + code);
        }
        return root;
    }

    private CompletableFuture<String> postForm(String url, Map<String, String> form) {
        StringBuilder body = new StringBuilder();
        for (Map.Entry<String, String> e : form.entrySet()) {
            if (body.length() > 0) body.append('&');
            body.append(URLEncoder.encode(e.getKey(), StandardCharsets.UTF_8))
                    .append('=')
                    .append(URLEncoder.encode(e.getValue(), StandardCharsets.UTF_8));
        }

        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(15))
                .header("User-Agent", USER_AGENT)
                .header("Referer", WEAPI_BASE + "/")
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString()));
        if (!cookies.isEmpty()) {
            builder.header("Cookie", buildCookieHeader());
        }
        return send(builder.build());
    }

    private CompletableFuture<String> send(HttpRequest request) {
        return http.sendAsync(request, HttpResponse.BodyHandlers.ofByteArray())
                .thenApply(resp -> {
                    if (resp.statusCode() / 100 != 2) {
                        throw new IllegalStateException("HTTP " + resp.statusCode());
                    }
                    captureCookies(resp);
                    byte[] raw = resp.body();
                    // eapi 响应是 AES 加密的，解开后有时还是 gzip
                    if (raw.length >= 16 && raw.length % 16 == 0) {
                        try {
                            byte[] dec = NeteaseCrypto.aes128EcbDecrypt(raw, NeteaseCrypto.eapiKey());
                            raw = dec.length > 1 && (dec[0] & 0xFF) == 0x1F && (dec[1] & 0xFF) == 0x8B
                                    ? gunzip(dec)
                                    : dec;
                        } catch (Exception ignored) {
                        }
                    }
                    return new String(raw, StandardCharsets.UTF_8);
                });
    }

    private void captureCookies(HttpResponse<?> resp) {
        for (String setCookie : resp.headers().allValues("set-cookie")) {
            String[] parts = setCookie.split(";")[0].split("=", 2);
            if (parts.length == 2 && !parts[0].isBlank()) {
                cookies.put(parts[0].trim(), parts[1].trim());
            }
        }
    }

    private String buildCookieHeader() {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> e : cookies.entrySet()) {
            if (sb.length() > 0) sb.append("; ");
            sb.append(e.getKey()).append('=').append(e.getValue());
        }
        return sb.toString();
    }

    private static byte[] gunzip(byte[] compressed) {
        try (GZIPInputStream gz = new GZIPInputStream(new ByteArrayInputStream(compressed));
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int n;
            while ((n = gz.read(buffer)) > 0) {
                out.write(buffer, 0, n);
            }
            return out.toByteArray();
        } catch (Exception e) {
            return compressed;
        }
    }

    private static List<Song> parseSongs(JsonArray arr, int limit) {
        List<Song> result = new ArrayList<>();
        for (JsonElement e : arr) {
            if (result.size() >= limit) break;
            JsonObject s = e.getAsJsonObject();
            if (!s.has("id")) continue;
            String id = s.get("id").getAsString();
            String title = textOr(s, "name", "Unknown");

            String artist = "Unknown Artist";
            JsonArray artists = s.has("ar") && s.get("ar").isJsonArray() ? s.getAsJsonArray("ar")
                    : s.has("artists") && s.get("artists").isJsonArray() ? s.getAsJsonArray("artists") : null;
            if (artists != null) {
                StringBuilder names = new StringBuilder();
                for (JsonElement a : artists) {
                    if (names.length() > 0) names.append('/');
                    names.append(textOr(a.getAsJsonObject(), "name", ""));
                }
                if (!names.isEmpty()) artist = names.toString();
            }

            String cover = null;
            JsonObject album = s.has("al") && s.get("al").isJsonObject() ? s.getAsJsonObject("al")
                    : s.has("album") && s.get("album").isJsonObject() ? s.getAsJsonObject("album") : null;
            if (album != null && album.has("picUrl") && !album.get("picUrl").isJsonNull()) {
                String value = album.get("picUrl").getAsString();
                if (!value.isBlank()) cover = value;
            }

            long duration = s.has("dt") ? s.get("dt").getAsLong()
                    : s.has("duration") ? s.get("duration").getAsLong() : 0L;
            result.add(new Song(id, title, artist, cover, duration));
        }
        return result;
    }

    private static String textOr(JsonObject obj, String key, String fallback) {
        return obj.has(key) && !obj.get(key).isJsonNull() ? obj.get(key).getAsString() : fallback;
    }

    public void close() {
        cookies.clear();
    }
}
