package dev.southside.manager;

import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import dev.southside.manager.identity.NativeBoxIdentityDetector;
import dev.southside.manager.identity.ServerIdentityDetector;
import dev.southside.manager.identity.ServerIdentityDetector.Detection;
import dev.southside.utils.ChatUtils;
import java.lang.ref.WeakReference;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.world.entity.player.Player;
import org.slf4j.Logger;

/** Resolves server identity for IRC without changing Minecraft's connection profile. */
public final class ServerIdentityManager {
    public static final ServerIdentityManager INSTANCE = new ServerIdentityManager();
    private static final Logger LOGGER = LogUtils.getLogger();
    // Add a factory here for each protocol. Every play session gets fresh detector state.
    private static final List<Function<ClientPacketListener, ServerIdentityDetector>> DETECTORS =
        List.of(NativeBoxIdentityDetector::new);

    public enum Mode { LOCAL, RESOLVING, AUTOMATIC, MANUAL }
    public record EntryMethod(String name, int color) {
        public Component label() {
            return Component.literal(name).withStyle(style -> style.withColor(color));
        }
    }

    public record Identity(ClientPacketListener connection, Mode mode, GameProfile local,
                           GameProfile server, int candidates, List<EntryMethod> entryMethods) {
        public Identity {
            entryMethods = List.copyOf(entryMethods);
        }
    }

    // Hooks/commands mutate on the game thread. Packet/IRC readers get an immutable snapshot.
    private volatile Identity identity = new Identity(null, Mode.LOCAL, null, null, 0, List.of());
    private List<ServerIdentityDetector> detectors = List.of();
    private final Map<ServerIdentityDetector, Detection> results = new LinkedHashMap<>();
    private WeakReference<Connection> announcementConnection = new WeakReference<>(null);
    private final Set<String> announced = new HashSet<>();
    private final Map<String, Detection> previousIdentities = new LinkedHashMap<>();
    private UUID previousLocalId;

    private ServerIdentityManager() {}

    public Identity current() {
        Identity value = identity;
        return value.connection() == Minecraft.getInstance().getConnection() ? value
            : new Identity(null, Mode.LOCAL, null, null, 0, List.of());
    }

    public UUID presenceUuid() {
        GameProfile profile = current().server();
        return profile == null ? null : profile.id();
    }

    public void begin(ClientPacketListener connection) {
        results.clear();
        if (connection == null) {
            detectors = List.of();
            publish(new Identity(null, Mode.LOCAL, null, null, 0, List.of()));
            return;
        }
        GameProfile local = connection.getLocalGameProfile();
        if (announcementConnection.get() != connection.getConnection()) {
            announcementConnection = new WeakReference<>(connection.getConnection());
            announced.clear();
            previousIdentities.clear();
        }
        if (!local.id().equals(previousLocalId)) previousIdentities.clear();
        previousLocalId = local.id();
        detectors = DETECTORS.stream().map(factory -> factory.apply(connection)).toList();
        for (ServerIdentityDetector detector : detectors) detector.resume(previousIdentities.get(detector.name()));
        boolean suspected = detectors.stream().anyMatch(detector -> detector.suspected() || announced.contains(detector.name()));
        List<EntryMethod> knownMethods = detectors.stream().filter(detector -> announced.contains(detector.name()))
            .sorted(java.util.Comparator.comparing(ServerIdentityDetector::name))
            .map(detector -> new EntryMethod(detector.name(), detector.displayColor())).toList();
        publish(new Identity(connection, suspected ? Mode.RESOLVING : Mode.LOCAL,
            local, suspected ? null : local, 0, knownMethods));
    }

    public void clear() {
        begin(null);
    }

    public void disconnect() {
        clear();
        previousIdentities.clear();
        previousLocalId = null;
        announcementConnection.clear();
        announced.clear();
    }

    public boolean useAutomatic() {
        ClientPacketListener connection = Minecraft.getInstance().getConnection();
        if (connection == null || Minecraft.getInstance().player == null) return false;
        boolean knownProxy = current().mode() == Mode.RESOLVING || !current().entryMethods().isEmpty();
        begin(connection);
        if (knownProxy) publish(new Identity(connection, Mode.RESOLVING, identity.local(), null, 0, identity.entryMethods()));
        // Remembered identity is only a candidate; fresh player-info evidence is mandatory.
        return true;
    }

    public List<GameProfile> selectableProfiles() {
        ClientPacketListener connection = Minecraft.getInstance().getConnection();
        if (connection == null) return List.of();
        return connection.getOnlinePlayers().stream().map(info -> info.getProfile())
            .sorted(java.util.Comparator.comparing(GameProfile::name)).toList();
    }

    public boolean select(String nameOrUuid) {
        ClientPacketListener connection = Minecraft.getInstance().getConnection();
        if (connection == null || Minecraft.getInstance().player == null) return false;
        List<GameProfile> matches = selectableProfiles().stream()
            .filter(profile -> profile.name().equals(nameOrUuid)
                || profile.id().toString().equalsIgnoreCase(nameOrUuid)).toList();
        if (matches.size() != 1) return false;
        if (identity.connection() != connection) begin(connection);
        for (ServerIdentityDetector detector : detectors) {
            if (announced.contains(detector.name())) {
                Detection selected = new Detection(true, matches.getFirst(), 1);
                previousIdentities.put(detector.name(), selected);
                detector.resume(selected);
            }
        }
        publish(new Identity(connection, Mode.MANUAL, identity.local(), matches.getFirst(), 1, identity.entryMethods()));
        return true;
    }

    public void onPlayerInfo(ClientPacketListener connection, ClientboundPlayerInfoUpdatePacket packet) {
        if (!accepts(connection)) return;
        update(detector -> detector.onPlayerInfo(packet));
    }

    public void onPlayerRemoved(ClientPacketListener connection, ClientboundPlayerInfoRemovePacket packet) {
        if (!accepts(connection)) return;
        if (identity.mode() == Mode.MANUAL && identity.server() != null
            && packet.profileIds().contains(identity.server().id())) {
            publish(new Identity(connection, Mode.MANUAL, identity.local(), null, 0, identity.entryMethods()));
        }
        update(detector -> detector.onPlayerRemoved(packet));
    }

    public void onPlayerAdded(Player player) {
        if (identity.connection() != Minecraft.getInstance().getConnection()) return;
        update(detector -> detector.onPlayerAdded(player));
    }

    private boolean accepts(ClientPacketListener connection) {
        if (connection != Minecraft.getInstance().getConnection() || Minecraft.getInstance().player == null) return false;
        if (identity.connection() != connection) begin(connection);
        return true;
    }

    private void update(Function<ServerIdentityDetector, Detection> observation) {
        boolean changed = false;
        for (ServerIdentityDetector detector : detectors) {
            Detection result = observation.apply(detector);
            if (result == null) continue;
            results.put(detector, result);
            if (result.detected() && result.profile() != null && identity.mode() != Mode.MANUAL) {
                previousIdentities.put(detector.name(), result);
            }
            changed = true;
            if (result.detected() && announced.add(detector.name())) {
                ChatUtils.sendInfo(Component.literal("已识别到：")
                    .append(new EntryMethod(detector.name(), detector.displayColor()).label()));
                LOGGER.info("Detected forwarding client: {}", detector.name());
            }
        }
        if (!changed) return;
        List<EntryMethod> detectedMethods = results.entrySet().stream().filter(entry -> entry.getValue().detected())
            .map(Map.Entry::getKey).sorted(java.util.Comparator.comparing(ServerIdentityDetector::name))
            .map(detector -> new EntryMethod(detector.name(), detector.displayColor())).toList();
        if (identity.mode() == Mode.MANUAL) {
            publish(new Identity(identity.connection(), Mode.MANUAL, identity.local(), identity.server(),
                identity.server() == null ? 0 : 1, detectedMethods));
            return;
        }
        Map<UUID, GameProfile> confirmed = new LinkedHashMap<>();
        for (Detection result : results.values()) {
            if (result.detected() && result.profile() != null) confirmed.put(result.profile().id(), result.profile());
        }
        // Multiple detectors must agree; never silently pick the first conflicting identity.
        GameProfile profile = confirmed.size() == 1 ? confirmed.values().iterator().next() : null;
        int candidates = confirmed.size() > 1 ? confirmed.size()
            : results.values().stream().mapToInt(Detection::candidates).max().orElse(0);
        publish(new Identity(identity.connection(), profile == null ? Mode.RESOLVING : Mode.AUTOMATIC,
            identity.local(), profile, candidates, detectedMethods));
    }

    private void publish(Identity updated) {
        Identity old = identity;
        identity = updated;
        if (old.mode() != updated.mode() || !Objects.equals(old.server(), updated.server())) {
            GameProfile profile = updated.server();
            LOGGER.info("IRC server identity: {}{}", updated.mode(),
                profile == null ? "" : " " + profile.name() + " (" + profile.id() + ")");
        }
    }
}
