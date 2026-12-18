package dev.southside.mixin.network;

import dev.southside.Southside;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.network.protocol.Packet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({ClientCommonPacketListenerImpl.class})
public class MixinClientCommonNetworkHandler {
   @Inject(
      method = {"Lnet/minecraft/client/multiplayer/ClientCommonPacketListenerImpl;onPacketError(Lnet/minecraft/network/protocol/Packet;Ljava/lang/Exception;)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   public void onOnPacketExceptionHead(Packet packet, Exception exception, CallbackInfo callbackInfo) {
      Southside.LOGGER.error("Unexpected error in ClientCommonNetworkHandlerMixin", exception);
      callbackInfo.cancel();
   }
}
