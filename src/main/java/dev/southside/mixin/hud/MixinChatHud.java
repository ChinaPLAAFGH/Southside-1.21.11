package dev.southside.mixin.hud;

import dev.southside.Southside;
import dev.southside.gui.hud.ChatRenderer;
import dev.southside.module.impl.render.Chatting;
import dev.southside.utils.MinecraftInstance;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.ChatComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({ChatComponent.class})
public abstract class MixinChatHud {
   @Inject(
      method = {"Lnet/minecraft/client/gui/components/ChatComponent;render(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/gui/Font;IIIZZ)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   public void onRenderHead(GuiGraphics drawContext, net.minecraft.client.gui.Font font, int currentTick, int mouseX, int mouseY, boolean focused, boolean displayTag, CallbackInfo callbackInfo) {
      if (MinecraftInstance.client.level != null) {
         Chatting chatting = Southside.INSTANCE.getModuleManager().getModuleByClass(Chatting.class);
         if (chatting.isEnabled()) {
            callbackInfo.cancel();
            ChatRenderer.renderChat(drawContext, currentTick, mouseX, mouseY);
         }
      }
   }

   @Shadow
   public abstract int getWidth();
}
