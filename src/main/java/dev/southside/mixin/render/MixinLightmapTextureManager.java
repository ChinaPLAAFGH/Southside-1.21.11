package dev.southside.mixin.render;

import dev.southside.Southside;
import dev.southside.module.impl.render.FullBright;
import net.minecraft.client.renderer.LightTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin({LightTexture.class})
public abstract class MixinLightmapTextureManager {
   @ModifyArgs(
      method = {"Lnet/minecraft/client/renderer/LightTexture;updateLightTexture(F)V"},
      at = @At(
         value = "INVOKE",
         target = "Lcom/mojang/blaze3d/buffers/Std140Builder;putFloat(F)Lcom/mojang/blaze3d/buffers/Std140Builder;",
         ordinal = 6
      )
   )
   private void modifyUpdate(Args args) {
      FullBright fullBright = Southside.INSTANCE.getModuleManager().getModuleByClass(FullBright.class);
      if (fullBright.isEnabled()) {
         args.set(0, 114514.0F);
      }
   }
}
