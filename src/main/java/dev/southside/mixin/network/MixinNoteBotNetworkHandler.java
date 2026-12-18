package dev.southside.mixin.network;

import net.minecraft.network.protocol.game.ClientboundBlockChangedAckPacket;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ClientboundSectionBlocksUpdatePacket;

import dev.southside.Southside;
import dev.southside.utils.notebot.NoteBotTransport;
import net.minecraft.client.multiplayer.ClientPacketListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public abstract class MixinNoteBotNetworkHandler {
    @Inject(method = "handleBlockUpdate", at = @At("TAIL"))
    private void appliedBlock(ClientboundBlockUpdatePacket packet, CallbackInfo ci) {
        if (!NoteBotTransport.isTracking()) return;
        Southside.INSTANCE.getEventBus().post(new NoteBotTransport.Applied(packet));
    }

    @Inject(method = "handleChunkBlocksUpdate", at = @At("TAIL"))
    private void appliedBlocks(ClientboundSectionBlocksUpdatePacket packet, CallbackInfo ci) {
        if (!NoteBotTransport.isTracking()) return;
        Southside.INSTANCE.getEventBus().post(new NoteBotTransport.Applied(packet));
    }

    @Inject(method = "handleBlockChangedAck", at = @At("TAIL"))
    private void appliedSequence(ClientboundBlockChangedAckPacket packet, CallbackInfo ci) {
        if (!NoteBotTransport.isTracking()) return;
        Southside.INSTANCE.getEventBus().post(new NoteBotTransport.Applied(packet));
    }

    @Inject(method = "handleMovePlayer", at = @At("TAIL"))
    private void appliedCorrection(ClientboundPlayerPositionPacket packet, CallbackInfo ci) {
        if (!NoteBotTransport.isTracking()) return;
        NoteBotTransport.invalidate();
        Southside.INSTANCE.getEventBus().post(new NoteBotTransport.Applied(packet));
    }
}
