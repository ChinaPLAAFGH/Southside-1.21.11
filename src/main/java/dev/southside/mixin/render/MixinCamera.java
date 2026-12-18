package dev.southside.mixin.render;

import dev.southside.Southside;
import dev.southside.module.impl.render.MotionCamera;
import dev.southside.module.impl.render.ViewClip;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({Camera.class})
public abstract class MixinCamera {
   @Shadow protected abstract void setPosition(Vec3 pos);
   @Shadow protected abstract void move(float x, float y, float z);
   @Shadow public abstract Vec3 position();

   @Shadow
   private float getMaxZoom(float distance) {
      throw new AssertionError();
   }

   @Unique private float southside$motionDistance = -1.0F;

   @Inject(method = "setup", at = {
      @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;setPosition(DDD)V", shift = At.Shift.AFTER),
      @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;setPosition(Lnet/minecraft/world/phys/Vec3;)V", shift = At.Shift.AFTER)
   }, require = 2)
   private void updateMotionCamera(net.minecraft.world.level.Level world, Entity focus, boolean thirdPerson, boolean inverseView, float tickDelta, CallbackInfo ci) {
      southside$motionDistance = -1.0F;
      Minecraft client = Minecraft.getInstance();
      if (client.gameRenderer == null || (Object)this != client.gameRenderer.getMainCamera()) {
         return;
      }
      MotionCamera motionCamera = southside$motionCamera();
      if (motionCamera == null || !motionCamera.isEnabled()) {
         return;
      }
      if (world != client.level || !(focus instanceof LocalPlayer player) || player != client.player || player.isSleeping()) {
         motionCamera.reset();
         return;
      }

      Vec3 anchor = motionCamera.update(world, focus, position(), thirdPerson);
      southside$motionDistance = motionCamera.getCurrentDistance();
      if (thirdPerson) {
         // Keep vanilla rotation and run its collision check from the smoothed anchor.
         setPosition(anchor);
      } else if (southside$motionDistance > 0.0F) {
         move(-getMaxZoom(southside$motionDistance), 0.0F, 0.0F);
      }
   }

   @ModifyArg(method = "setup", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;getMaxZoom(F)F"))
   private float applyMotionDistance(float vanillaDistance) {
      return southside$motionDistance >= 0.0F ? southside$motionDistance : vanillaDistance;
   }

   @Inject(method = "reset", at = @At("RETURN"))
   private void resetMotionCamera(CallbackInfo ci) {
      southside$motionDistance = -1.0F;
      Minecraft client = Minecraft.getInstance();
      if (client.gameRenderer != null && (Object)this == client.gameRenderer.getMainCamera()) {
         MotionCamera motionCamera = southside$motionCamera();
         if (motionCamera != null) {
            motionCamera.reset();
         }
      }
   }

   @Unique
   private static MotionCamera southside$motionCamera() {
      Southside client = Southside.INSTANCE;
      return client == null || client.getModuleManager() == null ? null
         : client.getModuleManager().getModuleByClass(MotionCamera.class);
   }

   @Inject(
      method = {"Lnet/minecraft/client/Camera;getMaxZoom(F)F"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void onClipToSpaceHead(float desiredDistance, CallbackInfoReturnable<Float> callbackInfoReturnable) {
      ViewClip viewClip = Southside.INSTANCE.getModuleManager().getModuleByClass(ViewClip.class);
      if (viewClip.isEnabled()) {
         float distance = desiredDistance * viewClip.scale.getValue().floatValue();
         callbackInfoReturnable.setReturnValue(distance);
         callbackInfoReturnable.cancel();
      }
   }
}
