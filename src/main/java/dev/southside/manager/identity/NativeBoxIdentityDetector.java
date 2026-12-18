package dev.southside.manager.identity;

import com.mojang.authlib.GameProfile;
import java.nio.charset.StandardCharsets;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket.Action;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket.Entry;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;

/** Matches NativeBox's original player-info packet followed by its hidden local alias. */
public final class NativeBoxIdentityDetector implements ServerIdentityDetector {
    private static final long PAIR_WINDOW_NANOS = 1_000_000_000L;
    private static final EnumSet<Action> MIRRORED_FIELDS = EnumSet.of(
        Action.INITIALIZE_CHAT, Action.UPDATE_GAME_MODE, Action.UPDATE_LATENCY,
        Action.UPDATE_DISPLAY_NAME, Action.UPDATE_HAT, Action.UPDATE_LIST_ORDER);
    private final ClientPacketListener connection;
    private final GameProfile local;
    private final boolean offlineProfile;
    private final boolean hint;
    private ClientboundPlayerInfoUpdatePacket previous;
    private long previousAt;
    private boolean hiddenLocal;
    private boolean detected;
    private UUID candidate;
    private UUID previousIdentity;
    private GameProfile resolved;
    private final Set<MirrorSignature> recognitionEvidence = new HashSet<>();
    private final Set<MirrorSignature> candidateEvidence = new HashSet<>();

    public NativeBoxIdentityDetector(ClientPacketListener connection) {
        this.connection = connection;
        local = connection.getLocalGameProfile();
        offlineProfile = local.id().equals(UUID.nameUUIDFromBytes(
            ("OfflinePlayer:" + local.name()).getBytes(StandardCharsets.UTF_8)));
        ServerData data = connection.getServerData();
        hint = offlineProfile && data != null
            && (containsName(data.name) || data.motd != null && containsName(data.motd.getString()));
        var selfInfo = connection.getPlayerInfo(local.id());
        hiddenLocal = selfInfo != null && !connection.getListedOnlinePlayers().contains(selfInfo);
    }

    @Override public String name() { return "NativeBox"; }
    @Override public int displayColor() { return 0xFF80AB; }
    @Override public boolean suspected() { return hint; }

    @Override
    public void resume(Detection previous) {
        if (previous == null || !previous.detected()) return;
        detected = true;
        previousIdentity = previous.profile() == null ? null : previous.profile().id();
    }

    @Override
    public Detection onPlayerInfo(ClientboundPlayerInfoUpdatePacket packet) {
        if (!offlineProfile) return null;
        Entry self = packet.entries().stream().filter(entry -> local.id().equals(entry.profileId())).findFirst().orElse(null);
        if (self != null && packet.actions().contains(Action.UPDATE_LISTED)) hiddenLocal = !self.listed();
        long now = System.nanoTime();
        ClientboundPlayerInfoUpdatePacket source = previous;
        long age = now - previousAt;
        // NativeBox writes the original packet, then a single hidden local alias.
        // Do not correlate the alias with an arbitrary older roster update.
        previous = self == null ? packet : null;
        previousAt = now;
        if (self == null || packet.entries().size() != 1 || source == null || !hiddenLocal
            || age < 0 || age > PAIR_WINDOW_NANOS || !source.actions().equals(packet.actions())
            || packet.actions().stream().noneMatch(MIRRORED_FIELDS::contains)
                && !(previousIdentity != null && packet.actions().contains(Action.ADD_PLAYER))) return null;
        if (packet.actions().contains(Action.ADD_PLAYER)
            && (self.profile() == null || !self.profile().name().equals(local.name())
                || !self.profile().properties().isEmpty())) return null;

        MirrorSignature signature = signature(packet.actions(), self);
        Minecraft mc = Minecraft.getInstance();
        List<GameProfile> matches = source.entries().stream()
            .filter(entry -> !local.id().equals(entry.profileId())
                && signature.equals(signature(source.actions(), entry)))
            .filter(entry -> mc.level == null || mc.level.getPlayerByUUID(entry.profileId()) == null)
            .map(entry -> connection.getPlayerInfo(entry.profileId()))
            .filter(Objects::nonNull).map(info -> info.getProfile()).distinct().toList();
        if (matches.isEmpty()) {
            if (resolved != null && source.entries().stream().anyMatch(entry -> entry.profileId().equals(resolved.id()))) {
                return invalidate();
            }
            return null;
        }
        if (!detected) {
            recognitionEvidence.add(signature);
            detected = recognitionEvidence.size() >= 2;
        }
        if (resolved != null && matches.stream().anyMatch(profile -> profile.id().equals(resolved.id()))) {
            resolved = matches.stream().filter(profile -> profile.id().equals(resolved.id())).findFirst().orElseThrow();
            return new Detection(detected, resolved, matches.size());
        }
        if (matches.size() != 1) {
            candidate = null;
            candidateEvidence.clear();
            resolved = null;
            return new Detection(detected, null, matches.size());
        }
        GameProfile match = matches.getFirst();
        if (!match.id().equals(candidate)) {
            candidate = match.id();
            candidateEvidence.clear();
            resolved = null;
        }
        // A previously confirmed identity on this same transport needs one fresh, unique
        // original/alias pair. A new UUID still requires two distinct observations.
        candidateEvidence.add(signature);
        if (match.id().equals(previousIdentity) || candidateEvidence.size() >= 2) resolved = match;
        return new Detection(detected, resolved, 1);
    }

    @Override
    public Detection onPlayerRemoved(ClientboundPlayerInfoRemovePacket packet) {
        previous = null;
        if (candidate != null && packet.profileIds().contains(candidate)
            || resolved != null && packet.profileIds().contains(resolved.id())
            || previousIdentity != null && packet.profileIds().contains(previousIdentity)) return invalidate();
        return null;
    }

    @Override
    public Detection onPlayerAdded(Player player) {
        if (player != Minecraft.getInstance().player
            && (resolved != null && player.getUUID().equals(resolved.id())
                || candidate != null && player.getUUID().equals(candidate)
                || previousIdentity != null && player.getUUID().equals(previousIdentity))) return invalidate();
        return null;
    }

    private Detection invalidate() {
        previous = null;
        candidate = null;
        previousIdentity = null;
        resolved = null;
        candidateEvidence.clear();
        return new Detection(detected, null, 0);
    }

    private static boolean containsName(String value) {
        return value != null && value.replaceAll("§.", "").toLowerCase(Locale.ROOT).contains("native box");
    }

    private static MirrorSignature signature(EnumSet<Action> actions, Entry entry) {
        // Compare only fields actually serialized by this action set. NativeBox replaces
        // profile/UUID and forces listed=false, so those fields intentionally differ.
        return new MirrorSignature(Set.copyOf(actions),
            actions.contains(Action.UPDATE_GAME_MODE) ? entry.gameMode() : null,
            actions.contains(Action.UPDATE_LATENCY) ? entry.latency() : 0,
            actions.contains(Action.UPDATE_DISPLAY_NAME) ? entry.displayName() : null,
            actions.contains(Action.UPDATE_HAT) && entry.showHat(),
            actions.contains(Action.UPDATE_LIST_ORDER) ? entry.listOrder() : 0,
            actions.contains(Action.INITIALIZE_CHAT) && entry.chatSession() != null ? entry.chatSession().sessionId() : null);
    }

    private record MirrorSignature(Set<Action> actions, GameType gameMode, int latency,
                                   Component displayName, boolean showHat, int listOrder, UUID chatSession) {}
}
