package dev.southside.mixin.misc;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.southside.command.impl.TextReplaceCommand;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.CommandSuggestions.SuggestionsList;
import net.minecraft.client.resources.language.FormattedBidiReorder;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SuggestionsList.class)
public class MixinChatSuggestionList {
   @Shadow @Final private String originalContents;

   @WrapOperation(method = "render", at = @At(value = "INVOKE",
      target = "Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Ljava/lang/String;III)V"))
   private void drawSuggestion(GuiGraphics graphics, Font font, String text, int x, int y, int color, Operation<Void> original) {
      if (this.originalContents.startsWith(TextReplaceCommand.REMOVE_ARGUMENT_PREFIX)) {
         FormattedCharSequence displayed = FormattedBidiReorder.reorder(FormattedText.of(text), Language.getInstance().isDefaultRightToLeft());
         graphics.drawString(font, displayed, x, y, color);
         return;
      }
      original.call(graphics, font, text, x, y, color);
   }
}
