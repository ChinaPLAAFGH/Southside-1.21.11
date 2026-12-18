package dev.southside.netease.skin;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

final class SkinHttp {
    private static final HttpClient CLIENT = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NEVER).build();

    static HttpRequest.Builder request(URI uri) {
        return HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(30))
                .header("User-Agent", "Southside-NEL/3.0 (skin integration)");
    }

    static HttpResponse<byte[]> send(HttpRequest request, int limit) throws IOException, InterruptedException {
        return CLIENT.send(request, HttpResponse.BodyHandlers.limiting(HttpResponse.BodyHandlers.ofByteArray(), limit));
    }

    static JsonObject json(HttpResponse<byte[]> response) throws IOException {
        try { return JsonParser.parseString(new String(response.body(), StandardCharsets.UTF_8)).getAsJsonObject(); }
        catch (RuntimeException error) { throw new IOException("Skin service returned invalid JSON (HTTP " + response.statusCode() + ")"); }
    }
}
