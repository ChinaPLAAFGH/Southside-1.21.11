package dev.southside.mixin.network;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientHandshakePacketListenerImpl;
import net.minecraft.network.Connection;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin({ClientHandshakePacketListenerImpl.class})
public class MixinClientLoginNetworkHandler {
   @Shadow
   @Final
   private Connection connection;
   @Shadow
   @Final
   private Minecraft minecraft;
}
