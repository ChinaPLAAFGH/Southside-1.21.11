package dev.southside.mixin.gui;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.southside.Southside;
import dev.southside.input.TextInputManager;
import dev.southside.gui.menu.MenuScreens;
import dev.southside.utils.ChatUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.ClickEvent.Action;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Screen.class)
public class MixinScreen {
   @Inject(method = "renderWithTooltipAndSubtitles", at = @At("TAIL"))
   private void renderPreedit(GuiGraphics context, int mouseX, int mouseY, float delta, CallbackInfo callback) {
      if (!MenuScreens.renderingPage()) TextInputManager.INSTANCE.renderPreedit(context);
   }

   @Inject(
      method = "Lnet/minecraft/client/gui/screens/Screen;defaultHandleGameClickEvent(Lnet/minecraft/network/chat/ClickEvent;Lnet/minecraft/client/Minecraft;Lnet/minecraft/client/gui/screens/Screen;)V",
      at = @At("HEAD"),
      cancellable = true
   )
   private static void onHandleTextClickHead(ClickEvent click, Minecraft minecraft, Screen screen, CallbackInfo callback) {
      if (!(click instanceof ClickEvent.RunCommand command) || !command.command().startsWith(".")) {
         return;
      }
      try {
         Southside.INSTANCE.getCommandManager().executeCommand(command.command().substring(1));
      } catch (CommandSyntaxException exception) {
         String message = exception.getMessage();
         if (message != null && Minecraft.getInstance().gui != null) {
            Minecraft.getInstance().gui.getChat().addMessage(
               Component.empty().append(ChatUtils.chatPrefix)
                  .append(Component.literal(message).setStyle(Style.EMPTY.withColor(ChatFormatting.RED)))
            );
         }
      }
      callback.cancel();
   }
}
