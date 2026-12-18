package dev.southside.mixin.misc;

import dev.southside.utils.ClientSounds;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({BuiltInRegistries.class})
public class MixinRegistries {
   @Inject(
      method = {"Lnet/minecraft/core/registries/BuiltInRegistries;bootStrap()V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/core/registries/BuiltInRegistries;createContents()V"
      )}
   )
   private static void onBootstrapInvoke(CallbackInfo callbackInfo) {
      Registry.register(BuiltInRegistries.SOUND_EVENT, ClientSounds.SIGMA_ENABLE_ID, ClientSounds.SIGMA_ENABLE);
      Registry.register(BuiltInRegistries.SOUND_EVENT, ClientSounds.SIGMA_DISABLE_ID, ClientSounds.SIGMA_DISABLE);
      Registry.register(BuiltInRegistries.SOUND_EVENT, ClientSounds.DEFAULT_ENABLE_ID, ClientSounds.DEFAULT_ENABLE);
      Registry.register(BuiltInRegistries.SOUND_EVENT, ClientSounds.DEFAULT_DISABLE_ID, ClientSounds.DEFAULT_DISABLE);
      Registry.register(BuiltInRegistries.SOUND_EVENT, ClientSounds.PIANO_ENABLE_ID, ClientSounds.PIANO_ENABLE);
      Registry.register(BuiltInRegistries.SOUND_EVENT, ClientSounds.PIANO_DISABLE_ID, ClientSounds.PIANO_DISABLE);
   }
}
