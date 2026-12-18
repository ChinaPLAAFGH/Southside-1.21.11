package dev.southside.mixin.entity;

import dev.southside.Southside;
import dev.southside.event.events.UpdateFoVEvent;
import net.minecraft.client.player.AbstractClientPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({AbstractClientPlayer.class})
public abstract class MixinAbstractClientPlayerEntity {
   @Inject(
      method = {"Lnet/minecraft/client/player/AbstractClientPlayer;getFieldOfViewModifier(ZF)F"},
      at = {@At("RETURN")},
      cancellable = true
   )
   private void onGetFovMultiplierReturn(CallbackInfoReturnable<Float> callbackInfoReturnable) {
      Float returnValue = callbackInfoReturnable.getReturnValue();
      UpdateFoVEvent getFovMultiplierEvent = new UpdateFoVEvent(returnValue);
      Southside.INSTANCE.getEventBus().postCancellable(getFovMultiplierEvent);
      callbackInfoReturnable.setReturnValue(getFovMultiplierEvent.getFovMultiplier());
   }
}
