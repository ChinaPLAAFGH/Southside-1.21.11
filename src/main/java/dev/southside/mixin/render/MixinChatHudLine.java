package dev.southside.mixin.render;

import dev.southside.utils.text.NameProtectManager;
import net.minecraft.client.GuiMessage.Line;
import net.minecraft.client.GuiMessageTag;
import net.minecraft.client.resources.language.ClientLanguage;
import net.minecraft.locale.Language;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.At.Shift;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({Line.class})
public class MixinChatHudLine {
   @Mutable
   @Shadow
   @Final
   private FormattedCharSequence content;

   @Inject(
      method = {"Lnet/minecraft/client/GuiMessage$Line;<init>(ILnet/minecraft/util/FormattedCharSequence;Lnet/minecraft/client/GuiMessageTag;Z)V"},
      at = {@At(
         value = "FIELD",
         target = "Lnet/minecraft/client/GuiMessage$Line;content:Lnet/minecraft/util/FormattedCharSequence;",
         opcode = 181,
         shift = Shift.AFTER
      )}
   )
   private void onInitField(int addedTime, FormattedCharSequence content, GuiMessageTag indicator, boolean endOfEntry, CallbackInfo callbackInfo) {
      // ClientLanguage already wrapped each line before chat added its indentation.
      if (!(Language.getInstance() instanceof ClientLanguage)) {
         this.content = NameProtectManager.withReplacements(this.content);
      }
   }
}
