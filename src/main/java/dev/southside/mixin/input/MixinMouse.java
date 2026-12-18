package dev.southside.mixin.input;

import dev.southside.Southside;
import dev.southside.event.events.MouseButtonEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({MouseHandler.class})
public class MixinMouse {
   @Shadow
   @Final
   private Minecraft minecraft;

   @Inject(
      method = {"Lnet/minecraft/client/MouseHandler;onButton(JLnet/minecraft/client/input/MouseButtonInfo;I)V"},
      at = {@At("TAIL")}
   )
   private void onMouseButtonTail(long windowHandle, net.minecraft.client.input.MouseButtonInfo event, int action, CallbackInfo callbackInfo) {
      if (windowHandle == this.minecraft.getWindow().handle()) {
         Southside.INSTANCE.getEventBus().dispatch(new MouseButtonEvent(event.button(), action, event.modifiers()));
      }
   }
}
