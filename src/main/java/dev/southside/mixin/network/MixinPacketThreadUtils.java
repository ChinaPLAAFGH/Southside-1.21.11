package dev.southside.mixin.network;

import dev.southside.utils.network.PacketThreadUtils;
import net.minecraft.network.PacketListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketUtils;
import net.minecraft.util.thread.BlockableEventLoop;
import org.slf4j.Logger;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({PacketUtils.class})
public class MixinPacketThreadUtils {
   @Shadow
   @Final
   private static Logger LOGGER;

   @Inject(
      method = {"Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/network/PacketProcessor;)V"},
      at = {@At("HEAD")},
      cancellable = true,
      require = 0
   )
   private static <T extends PacketListener> void onForceMainThreadHead(
      Packet<T> packet, T listener, net.minecraft.network.PacketProcessor executor, CallbackInfo callbackInfo
   ) {
      callbackInfo.cancel();
      PacketThreadUtils.forceMainThread(LOGGER, packet, listener, executor);
   }
}
