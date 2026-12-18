package dev.southside.utils.network;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ServerboundPlayerInputPacket;
import net.minecraft.world.entity.player.Input;

/** Shift is an input bit in 1.21.11, rather than a player-command action. */
public final class PlayerInputPackets {
    private PlayerInputPackets() {}
    public static ServerboundPlayerInputPacket withShift(LocalPlayer player, boolean shift) {
        Input input = player.input.keyPresses;
        return new ServerboundPlayerInputPacket(new Input(input.forward(), input.backward(), input.left(), input.right(), input.jump(), shift, input.sprint()));
    }
}
