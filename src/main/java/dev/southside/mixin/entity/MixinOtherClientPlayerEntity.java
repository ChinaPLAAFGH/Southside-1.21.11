package dev.southside.mixin.entity;

import com.mojang.authlib.GameProfile;
import dev.southside.mixininterfaces.PositionAccess;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.At.Shift;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({RemotePlayer.class})
public abstract class MixinOtherClientPlayerEntity extends Entity implements PositionAccess {
   @Unique
   private int interpolationTicks;
   @Unique
   private Vec3 interpolatedPosition;
   @Unique
   private Vec3 targetPosition;

   @Override
   public Vec3 getInterpolatedPosition() {
      return this.interpolatedPosition;
   }

   @Override
   public void setTargetPosition(Vec3 position) {
      this.targetPosition = position;
   }

   @Override
   @Unique
   public void setInterpolatedPosition(Vec3 position) {
      this.interpolatedPosition = position;
   }

   public MixinOtherClientPlayerEntity() {
      super(null, null);
   }

   @Override
   public Vec3 getTargetPosition() {
      return this.targetPosition;
   }

   @Inject(
      method = {"Lnet/minecraft/client/player/RemotePlayer;aiStep()V"},
      at = {@At(
         value = "FIELD",
         target = "Lnet/minecraft/client/player/RemotePlayer;lerpHeadSteps:I",
         opcode = 180,
         ordinal = 0,
         shift = Shift.BEFORE
      )}
   )
   private void interpolateBoundingBox(CallbackInfo callbackInfo) {
      if (this.interpolationTicks > 0) {
         double fraction = 1.0 / (double)this.interpolationTicks;
         double x = Mth.lerp(fraction, this.interpolatedPosition.x, this.targetPosition.x);
         double y = Mth.lerp(fraction, this.interpolatedPosition.y, this.targetPosition.y);
         double z = Mth.lerp(fraction, this.interpolatedPosition.z, this.targetPosition.z);
         this.interpolatedPosition = new Vec3(x, y, z);
         this.setBoundingBox(this.dimensions.makeBoundingBox(this.interpolatedPosition));
         this.interpolationTicks--;
      }
   }

   @Inject(
      method = {"Lnet/minecraft/client/player/RemotePlayer;<init>(Lnet/minecraft/client/multiplayer/ClientLevel;Lcom/mojang/authlib/GameProfile;)V"},
      at = {@At("TAIL")}
   )
   private void onInitTail(ClientLevel world, GameProfile profile, CallbackInfo callbackInfo) {
      this.interpolatedPosition = this.targetPosition = Vec3.ZERO;
   }

   @Override
   public void setInterpolationTicks(int ticks) {
      this.interpolationTicks = ticks;
   }

   @Override
   public int getInterpolationTicks() {
      return this.interpolationTicks;
   }
}
