package dev.southside.mixin.gui;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.multiplayer.ServerReconfigScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({ServerReconfigScreen.class})
public class MixinReconfiguringScreen {
   @Shadow
   private Button disconnectButton;

   @Inject(
      method = {"Lnet/minecraft/client/gui/screens/multiplayer/ServerReconfigScreen;tick()V"},
      at = {@At("TAIL")}
   )
   private void onTickTail(CallbackInfo callbackInfo) {
      if (this.disconnectButton != null && !this.disconnectButton.active) {
         this.disconnectButton.active = true;
      }
   }

   @Inject(
      method = {"Lnet/minecraft/client/gui/screens/multiplayer/ServerReconfigScreen;init()V"},
      at = {@At("TAIL")}
   )
   private void onInitTail(CallbackInfo callbackInfo) {
      if (this.disconnectButton != null) {
         this.disconnectButton.active = true;
      }
   }
}
