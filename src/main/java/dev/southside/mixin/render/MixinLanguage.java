package dev.southside.mixin.render;

import dev.southside.utils.text.NameProtectManager;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.locale.Language;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({Language.class})
public abstract class MixinLanguage {
   @Inject(
      method = {"Lnet/minecraft/locale/Language;getVisualOrder(Ljava/util/List;)Ljava/util/List;"},
      at = {@At("RETURN")},
      cancellable = true
   )
   private void onReorderReturn(CallbackInfoReturnable<List<FormattedCharSequence>> callbackInfoReturnable) {
      List<FormattedCharSequence> orderedTexts = callbackInfoReturnable.getReturnValue();
      List<FormattedCharSequence> protectedTexts = new ArrayList<>();

      for (FormattedCharSequence orderedText : orderedTexts) {
         protectedTexts.add(NameProtectManager.withReplacements(orderedText));
      }

      callbackInfoReturnable.setReturnValue(protectedTexts);
   }
}
