package dev.southside.mixin.network;

import net.minecraft.network.protocol.handshake.ClientIntentionPacket;
import org.spongepowered.asm.mixin.Mixin;

@Mixin({ClientIntentionPacket.class})
public abstract class MixinHandshakeC2SPacket {
}
