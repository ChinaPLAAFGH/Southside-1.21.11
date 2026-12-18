package dev.southside.netease.skin;

import com.mojang.authlib.GameProfile;
import dev.southside.Southside;
import dev.southside.mixininterfaces.PlayerSkinAccess;
import java.io.IOException;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.*;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.world.entity.player.PlayerSkin;

/** Direct local NetEase skins for embedded NEL connections, independent of the auth/IRC transport. */
public final class NelSkins {
    private static final Map<Integer, Session> SESSIONS = new ConcurrentHashMap<>();
    private static final long SUCCESS_TTL = TimeUnit.MINUTES.toMillis(10);
    private static final long RETRY_TTL = TimeUnit.MINUTES.toMillis(1);

    private NelSkins() { }

    private static final class Workers {
        static final ThreadPoolExecutor LOOKUPS = executor(4, 256, "NEL-skin-lookup-");
    }

    public static void register(int port, String gameId, String ownName, String userId, String token) {
        Session current = SESSIONS.get(port);
        if (current != null && current.gameId.equals(gameId) && current.ownName.equals(ownName) && current.userId.equals(userId)) {
            current.credentials = new NeteaseSkinLookup.Credentials(userId, token);
            return;
        }
        Session previous = SESSIONS.put(port, new Session(port, gameId, ownName, userId, token));
        if (previous != null) previous.clearTextures();
        Southside.LOGGER.info("NEL skin session registered on local port {} (direct CDN textures)", port);
    }

    public static void unregister(int port) {
        Session session = SESSIONS.remove(port);
        if (session != null) session.clearTextures();
    }

    /** Release GPU textures on leaving a world; keep relay registration for reconnecting. */
    public static void disconnected() { SESSIONS.values().forEach(Session::clearTextures); }

    public static boolean ownsConnection(java.net.SocketAddress address) {
        return address instanceof java.net.InetSocketAddress socket && socket.getAddress() != null
                && socket.getAddress().isLoopbackAddress() && SESSIONS.containsKey(socket.getPort());
    }

    public static void refresh(int port, String userId, String token) {
        Session session = SESSIONS.get(port);
        if (session != null) session.credentials = token == null ? null : new NeteaseSkinLookup.Credentials(userId, token);
    }

    /** Start at ADD_PLAYER, as the original packet path did, even before the player is rendered. */
    public static void onPlayerList(ClientPacketListener handler, ClientboundPlayerInfoUpdatePacket packet) {
        if (activeSession() == null || Minecraft.getInstance().getConnection() != handler) return;
        for (var addition : packet.newEntries()) {
            var entry = handler.getPlayerInfo(addition.profileId());
            if (entry == null) continue;
            Supplier<PlayerSkin> supplier = texturesSupplier(entry.getProfile());
            // Vanilla uses putIfAbsent for ADD_PLAYER. Update the live entry, including
            // one already carrying a memoized default/old supplier, without Remove+Add.
            if (supplier != null) ((PlayerSkinAccess) entry).southside$setSkinTextures(supplier);
        }
    }

    /** Null means this is not an embedded NEL connection; leave vanilla and other mods untouched. */
    public static Supplier<PlayerSkin> texturesSupplier(GameProfile profile) {
        Session session = activeSession();
        if (session == null || profile.name() == null || !profile.name().matches("[A-Za-z0-9_]{1,16}")) return null;
        Minecraft client = Minecraft.getInstance();
        PlayerSkin defaultSkin = DefaultPlayerSkin.get(profile);
        Supplier<PlayerSkin> fallback = () -> defaultSkin;
        session.lookup(profile.name());
        return new Supplier<>() {
            private Supplier<PlayerSkin> textures = fallback;
            private CompletableFuture<NelSkinTextures.Texture> observed;

            @Override public PlayerSkin get() {
                if (activeSession() != session) return fallback.get();
                CompletableFuture<NelSkinTextures.Texture> future = session.lookup(profile.name()).future;
                if (future != observed) {
                    observed = future;
                    future.whenComplete((skin, failure) -> {
                        if (failure != null) return;
                        client.execute(() -> {
                            if (observed != future || activeSession() != session || !session.current(profile.name(), future)) return;
                            if (skin == null) {
                                textures = fallback;
                                return;
                            }
                            // A local render override: do not alter signed profile properties
                            // or claim that a directly downloaded PNG has a Mojang signature.
                            PlayerSkin ready = new PlayerSkin(new net.minecraft.core.ClientAsset.ResourceTexture(skin.id(), skin.id()), null, null, skin.model(), false);
                            textures = () -> ready;
                            Southside.LOGGER.info("NEL direct skin applied for {} (model {})", profile.name(), skin.model());
                        });
                    });
                }
                return textures.get();
            }
        };
    }

    private static Session activeSession() {
        if (SESSIONS.isEmpty()) return null;
        var client = Minecraft.getInstance();
        var server = client.getCurrentServer();
        if (server == null || client.isLocalServer()) return null;
        ServerAddress address = ServerAddress.parseString(server.ip);
        String host = address.getHost();
        if (!host.equals("127.0.0.1") && !host.equalsIgnoreCase("localhost") && !host.equals("::1") && !host.equals("[::1]")) return null;
        return SESSIONS.get(address.getPort());
    }

    private static ThreadPoolExecutor executor(int threads, int capacity, String name) {
        return new ThreadPoolExecutor(threads, threads, 30, TimeUnit.SECONDS, new ArrayBlockingQueue<>(capacity),
                Thread.ofPlatform().daemon().name(name, 0).factory(), new ThreadPoolExecutor.AbortPolicy());
    }

    private static final class Lookup {
        final CompletableFuture<NelSkinTextures.Texture> future = new CompletableFuture<>();
        volatile long expiresAt = Long.MAX_VALUE;
    }

    private static final Lookup NO_LOOKUP = new Lookup();
    static { NO_LOOKUP.future.complete(null); }

    private static final class Session {
        final int port;
        final String gameId, ownName, userId;
        final ConcurrentHashMap<String, Lookup> players = new ConcurrentHashMap<>();
        volatile NeteaseSkinLookup.Credentials credentials;
        private volatile NelSkinTextures textures = new NelSkinTextures();

        Session(int port, String gameId, String ownName, String userId, String token) {
            this.port = port; this.gameId = gameId; this.ownName = ownName; this.userId = userId;
            credentials = new NeteaseSkinLookup.Credentials(userId, token);
        }

        boolean active() { return SESSIONS.get(port) == this && credentials != null; }

        Lookup lookup(String name) {
            String key = name.toLowerCase(Locale.ROOT);
            long now = System.currentTimeMillis();
            if (players.size() >= 4096) {
                players.entrySet().removeIf(entry -> entry.getValue().expiresAt < now);
                if (players.size() >= 4096 && !players.containsKey(key)) return NO_LOOKUP;
            }
            return players.compute(key, (ignored, existing) -> {
                if (existing != null && existing.expiresAt > now) return existing;
                Lookup result = new Lookup();
                NelSkinTextures cache = textures;
                NeteaseSkinLookup.Credentials login = credentials;
                try {
                    Workers.LOOKUPS.execute(() -> {
                        try {
                            if (!active()) throw new CancellationException();
                            NeteaseSkinLookup.Skin skin = NeteaseSkinLookup.find(login, gameId, ownName, name);
                            if (skin == null) {
                                Southside.LOGGER.info("NEL skin lookup found no matching Java skin for {}", name);
                                finish(result, null, null, name); return;
                            }
                            cache.load(skin, login, () -> active() && textures == cache).whenComplete((loaded, error) -> {
                                if (error == null) Southside.LOGGER.info("NEL direct skin loaded for {} (skin {}, model {})", name, skin.id(), skin.mode());
                                finish(result, loaded, error, name);
                            });
                        } catch (Exception error) {
                            if (error instanceof InterruptedException) Thread.currentThread().interrupt();
                            finish(result, null, error, name);
                        }
                    });
                } catch (RejectedExecutionException busy) { finish(result, null, busy, name); }
                return result;
            });
        }

        private synchronized void clearTextures() {
            NelSkinTextures previous = textures;
            textures = new NelSkinTextures();
            players.clear();
            previous.close();
        }

        private boolean current(String name, CompletableFuture<NelSkinTextures.Texture> expected) {
            Lookup lookup = players.get(name.toLowerCase(Locale.ROOT));
            return lookup != null && lookup.future == expected;
        }

        private void finish(Lookup result, NelSkinTextures.Texture skin, Throwable failure, String name) {
            while ((failure instanceof CompletionException || failure instanceof ExecutionException) && failure.getCause() != null)
                failure = failure.getCause();
            result.expiresAt = System.currentTimeMillis() + (failure == null ? SUCCESS_TTL : RETRY_TTL);
            if (failure != null && active() && !(failure instanceof CancellationException) && !(failure instanceof RejectedExecutionException)) {
                // Never print session tokens, response bodies, or download URLs.
                Southside.LOGGER.warn("NEL skin for {} is unavailable ({}); retrying later", name,
                        failure instanceof IOException ? failure.getMessage() : failure.getClass().getSimpleName());
            }
            if (failure == null) result.future.complete(skin);
            else result.future.completeExceptionally(failure);
        }
    }
}
