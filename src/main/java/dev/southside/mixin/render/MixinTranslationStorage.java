package dev.southside.mixin.render;

import dev.southside.utils.text.NameProtectManager;
import net.minecraft.client.resources.language.ClientLanguage;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({ClientLanguage.class})
public class MixinTranslationStorage {
   @Inject(
      method = {"Lnet/minecraft/client/resources/language/ClientLanguage;getVisualOrder(Lnet/minecraft/network/chat/FormattedText;)Lnet/minecraft/util/FormattedCharSequence;"},
      at = {@At("RETURN")},
      cancellable = true
   )
   private void onReorderReturn(CallbackInfoReturnable<FormattedCharSequence> callbackInfoReturnable) {
      FormattedCharSequence returnValue = callbackInfoReturnable.getReturnValue();
      if (returnValue != null) {
         callbackInfoReturnable.setReturnValue(NameProtectManager.withReplacements(returnValue));
      }
   }
}
