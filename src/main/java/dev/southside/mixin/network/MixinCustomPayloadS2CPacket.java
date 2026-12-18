package dev.southside.mixin.network;

import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import org.spongepowered.asm.mixin.Mixin;

@Mixin({ClientboundCustomPayloadPacket.class})
public class MixinCustomPayloadS2CPacket {
}
