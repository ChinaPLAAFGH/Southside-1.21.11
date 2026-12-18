package dev.southside.manager.identity;

import com.mojang.authlib.GameProfile;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.world.entity.player.Player;

/** One instance per play session; invoked on the game thread after vanilla applies the packet. */
public interface ServerIdentityDetector {
    String name();

    /** RGB color of the entry-method name in recognition announcements and identity status. */
    default int displayColor() { return 0xAAAAAA; }

    /** A hint may suppress a temporary IRC identity, but must not trigger a detection announcement. */
    boolean suspected();

    /** Same transport/local profile only. Treat this as a candidate requiring fresh evidence. */
    default void resume(Detection previous) {}

    /** Null means no new evidence. A detected proxy may still have an ambiguous player identity. */
    Detection onPlayerInfo(ClientboundPlayerInfoUpdatePacket packet);

    default Detection onPlayerRemoved(ClientboundPlayerInfoRemovePacket packet) { return null; }
    default Detection onPlayerAdded(Player player) { return null; }

    record Detection(boolean detected, GameProfile profile, int candidates) {}
}
