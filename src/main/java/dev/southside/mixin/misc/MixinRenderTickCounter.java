package dev.southside.mixin.misc;

import dev.southside.mixininterfaces.TickTimeAccessor;
import dev.southside.utils.MinecraftTickTimerUtils;
import net.minecraft.client.DeltaTracker.Timer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({Timer.class})
public class MixinRenderTickCounter implements TickTimeAccessor {
   @Mutable
   @Shadow
   @Final
   public float msPerTick;
   @Shadow
   public float deltaTicks;

   @Inject(
      method = {"Lnet/minecraft/client/DeltaTracker$Timer;advanceGameTime(J)I"},
      at = {@At(
         value = "FIELD",
         target = "Lnet/minecraft/client/DeltaTracker$Timer;lastMs:J",
         opcode = 181
      )}
   )
   private void onBeginRenderTickField(long timeMillis, CallbackInfoReturnable<Integer> callbackInfoReturnable) {
      this.deltaTicks = this.deltaTicks * MinecraftTickTimerUtils.getMultiplier();
   }

   @Override
   public void setTickTime(float msPerTick) {
      this.msPerTick = msPerTick;
   }
}
