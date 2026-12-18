package dev.southside.mixin.render;

import dev.southside.module.impl.render.WorldManager;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biome.Precipitation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({Biome.class})
public class MixinBiome {
   @Inject(
      method = {"Lnet/minecraft/world/level/biome/Biome;getPrecipitationAt(Lnet/minecraft/core/BlockPos;I)Lnet/minecraft/world/level/biome/Biome$Precipitation;"},
      at = {@At("RETURN")},
      cancellable = true
   )
   private void onGetPrecipitationReturn(BlockPos blockPos, int seaLevel, CallbackInfoReturnable<Precipitation> callbackInfoReturnable) {
      if (WorldManager.forceSnow) {
         callbackInfoReturnable.setReturnValue(Precipitation.SNOW);
      } else if (WorldManager.forceRain) {
         callbackInfoReturnable.setReturnValue(Precipitation.RAIN);
      }
   }

   @Inject(
      method = {"Lnet/minecraft/world/level/biome/Biome;hasPrecipitation()Z"},
      at = {@At("RETURN")},
      cancellable = true
   )
   private void onHasPrecipitationReturn(CallbackInfoReturnable<Boolean> callbackInfoReturnable) {
      if (WorldManager.forceSnow || WorldManager.forceRain) {
         callbackInfoReturnable.setReturnValue(true);
      }
   }

   @Inject(
      method = {"Lnet/minecraft/world/level/biome/Biome;warmEnoughToRain(Lnet/minecraft/core/BlockPos;I)Z"},
      at = {@At("RETURN")},
      cancellable = true
   )
   private void onDoesNotSnowReturn(BlockPos blockPos, int seaLevel, CallbackInfoReturnable<Boolean> callbackInfoReturnable) {
      if (WorldManager.forceSnow) {
         callbackInfoReturnable.setReturnValue(false);
      }
   }
}
