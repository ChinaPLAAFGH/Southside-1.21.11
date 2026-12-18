package dev.southside.netease.skin;

import codexus.cipher.utils.cipher.TokenUtil;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpRequest;
import java.util.UUID;

/** Uses the same authenticated endpoints as EastSideNEL, directly through the embedded session. */
final class NeteaseSkinLookup {
    private static final String GAME = "https://x19apigatewayobt.nie.netease.com";
    private static final String LOBBY = "https://x19mclobt.nie.netease.com";
    private static final int[] GAME_TYPES = {2, 8, 9, 7, 10};

    record Skin(String id, int mode) { }
    record Credentials(String userId, String token) {
        @Override public String toString() { return "Credentials[redacted]"; }
    }

    static Skin find(Credentials credentials, String gameId, String ownName, String name) throws IOException, InterruptedException {
        String target = name.equalsIgnoreCase(ownName) ? credentials.userId() : null;
        int gameType = 2;
        if (target == null) {
            for (int type : GAME_TYPES) {
                JsonObject body = new JsonObject();
                body.addProperty("game_id", gameId);
                body.addProperty("game_type", type);
                body.addProperty("name", name);
                JsonObject response = post(GAME, "/game-character/query/search-by-character", body, credentials);
                if (code(response) != 0) continue;
                for (JsonElement item : entities(response)) {
                    JsonObject role = item.getAsJsonObject();
                    // Search may return partial matches: never use an unrelated player's skin.
                    if (name.equalsIgnoreCase(text(role, "name")) && (!role.has("game_id") || gameId.equals(text(role, "game_id")))) {
                        target = text(role, "user_id"); gameType = type; break;
                    }
                }
                if (target != null && !target.isBlank()) break;
            }
        }
        if (target == null || target.isBlank()) return null;
        JsonObject body = new JsonObject();
        body.addProperty("user_id", target);
        JsonObject response = post(GAME, "/user-game-skin/query/search-by-type", body, credentials);
        requireSuccess(response);
        Skin fallback = null;
        for (JsonElement item : entities(response)) {
            JsonObject skin = item.getAsJsonObject();
            if (!skin.has("skin_type") || skin.get("skin_type").getAsInt() != 31) continue;
            if (skin.has("client_type") && !"java".equalsIgnoreCase(text(skin, "client_type"))) continue;
            String id = text(skin, "skin_id");
            int mode = skin.has("skin_mode") ? skin.get("skin_mode").getAsInt() : 0;
            if (!id.matches("[A-Za-z0-9_-]{1,64}") || mode < 0 || mode > 1) continue;
            Skin found = new Skin(id, mode);
            if (skin.has("game_type") && skin.get("game_type").getAsInt() == gameType) return found;
            if (fallback == null) fallback = found;
        }
        return fallback;
    }

    static URI downloadUrl(Credentials credentials, String skinId) throws IOException, InterruptedException {
        JsonObject body = new JsonObject();
        body.addProperty("item_id", skinId);
        JsonObject response = post(LOBBY, "/user-item-download-v2", body, credentials);
        requireSuccess(response);
        JsonArray items = entities(response);
        if (response.has("entity") && response.get("entity").isJsonObject()) items.add(response.get("entity"));
        for (JsonElement item : items) {
            JsonObject entity = item.getAsJsonObject();
            if (!entity.has("sub_entities") || !entity.get("sub_entities").isJsonArray()) continue;
            for (JsonElement sub : entity.getAsJsonArray("sub_entities")) {
                String url = text(sub.getAsJsonObject(), "res_url");
                if (!url.isBlank()) return URI.create(url);
            }
        }
        throw new IOException("NetEase did not return a skin image URL");
    }

    private static JsonObject post(String host, String path, JsonObject body, Credentials credentials) throws IOException, InterruptedException {
        String json = body.toString();
        var request = SkinHttp.request(URI.create(host + path)).header("Content-Type", "application/json; charset=utf-8")
                .header("X_TRACE_ID", UUID.randomUUID().toString().replace("-", ""));
        TokenUtil.computeHttpRequestToken(path, json, credentials.userId(), credentials.token()).forEach(request::header);
        var response = SkinHttp.send(request.POST(HttpRequest.BodyPublishers.ofString(json)).build(), 1_048_576);
        if (response.statusCode() != 200) throw new IOException("NetEase skin lookup returned HTTP " + response.statusCode());
        return SkinHttp.json(response);
    }

    private static int code(JsonObject object) { return object.has("code") ? object.get("code").getAsInt() : 0; }
    private static void requireSuccess(JsonObject object) throws IOException {
        if (code(object) != 0) throw new IOException("NetEase skin lookup returned code " + code(object));
    }
    private static String text(JsonObject object, String key) {
        JsonElement value = object.get(key);
        return value == null || value.isJsonNull() ? "" : value.getAsString();
    }
    private static JsonArray entities(JsonObject object) {
        return object.has("entities") && object.get("entities").isJsonArray() ? object.getAsJsonArray("entities") : new JsonArray();
    }
}
