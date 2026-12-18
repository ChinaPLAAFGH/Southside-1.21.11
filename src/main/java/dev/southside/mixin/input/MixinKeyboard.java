package dev.southside.mixin.input;

import dev.southside.Southside;
import dev.southside.input.TextInputManager;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import dev.southside.event.events.KeyPressEvent;
import dev.southside.event.events.KeyInputEvent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({KeyboardHandler.class})
public class MixinKeyboard {
   @Inject(method = "charTyped", at = @At("HEAD"), cancellable = true)
   private void onUnicodeInput(long window, net.minecraft.client.input.CharacterEvent event, CallbackInfo callback) {
      if (window == minecraft.getWindow().handle() && TextInputManager.INSTANCE.commitCodePoint(event.codepoint())) {
         callback.cancel();
      }
   }

   @Shadow
   @Final
   private Minecraft minecraft;

   @Inject(
      method = {"Lnet/minecraft/client/KeyboardHandler;keyPress(JILnet/minecraft/client/input/KeyEvent;)V"},
      at = {@At("HEAD")}
   )
   public void onKeyInput(long windowHandle, int action, net.minecraft.client.input.KeyEvent event, CallbackInfo callbackInfo) {
      int keyCode = event.key(), scancode = event.scancode(), modifiers = event.modifiers();
      if (windowHandle == this.minecraft.getWindow().handle() && Minecraft.getInstance().screen == null) {
         Southside.INSTANCE.getEventBus().post(new KeyInputEvent(keyCode, scancode, action, modifiers));
         if (action == 1 && keyCode != -1) {
            Southside.INSTANCE.getEventBus().post(new KeyPressEvent(keyCode));
         }
      }
   }
}
