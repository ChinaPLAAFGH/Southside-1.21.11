package dev.southside.mixin.entity;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.southside.Southside;
import dev.southside.event.events.JumpEvent;
import dev.southside.module.impl.render.OldHitting;
import dev.southside.utils.types.Rotation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.network.protocol.game.VecDeltaCodec;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import dev.southside.manager.ServerPacketManager;
import dev.southside.mixininterfaces.PositionAccess;
import dev.southside.utils.rotation.RotationUtils;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({LivingEntity.class})
public abstract class MixinLivingEntity extends Entity {
   @Unique
   private JumpEvent jumpEvent;

   @Inject(
      method = {"Lnet/minecraft/world/entity/LivingEntity;getCurrentSwingDuration()I"},
      at = {@At("RETURN")},
      cancellable = true
   )
   private void onGetHandSwingDurationReturn(CallbackInfoReturnable<Integer> callbackInfo) {
      if ((Object) this != Minecraft.getInstance().player) {
         return;
      }
      OldHitting oldHitting = Southside.INSTANCE.getModuleManager().getModuleByClass(OldHitting.class);
      if (oldHitting.isEnabled()) {
         double swingSpeed = oldHitting.speed.asDouble();
         if (swingSpeed != 0.0) {
            callbackInfo.setReturnValue((int) Math.max(1.0, callbackInfo.getReturnValue() / Math.abs(swingSpeed)));
         }
      }
   }

   @Inject(
      method = {"Lnet/minecraft/world/entity/LivingEntity;jumpFromGround()V"},
      at = {@At("HEAD")}
   )
   private void onJumpHead(CallbackInfo callbackInfo) {
      if (Minecraft.getInstance().player != null && (LivingEntity)(Object)this == Minecraft.getInstance().player) {
         this.jumpEvent = new JumpEvent(this.getYRot());
         Southside.INSTANCE.getEventBus().dispatch(this.jumpEvent);
      }
   }

   @ModifyExpressionValue(
      method = {"Lnet/minecraft/world/entity/LivingEntity;jumpFromGround()V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/world/entity/LivingEntity;getYRot()F"
      )}
   )
   private float modifyJumpYaw(float originalYaw) {
      return this.jumpEvent == null ? originalYaw : this.jumpEvent.getYaw();
   }

   @ModifyExpressionValue(
      method = {"Lnet/minecraft/world/entity/LivingEntity;updateFallFlyingMovement(Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/phys/Vec3;"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/world/entity/LivingEntity;getXRot()F"
      )}
   )
   private float modifyGlidingPitch(float originalPitch) {
      if ((Object) this != Minecraft.getInstance().player || !RotationUtils.isSilentMoveFixActive()) {
         return originalPitch;
      }
      Rotation rotation = RotationUtils.getRotation();
      return rotation == null ? originalPitch : rotation.pitch;
   }

   public MixinLivingEntity() {
      super(null, null);
   }

   @ModifyExpressionValue(
      method = {"Lnet/minecraft/world/entity/LivingEntity;tick()V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/world/entity/LivingEntity;getYRot()F"
      )},
      slice = {@Slice(
         to = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;getYRot()F",
            ordinal = 1
         )
      )}
   )
   private float modifyTickYaw(float originalYaw) {
      if ((Object) this != Minecraft.getInstance().player) {
         return originalYaw;
      }
      Rotation rotation = RotationUtils.getRotation();
      return rotation == null ? originalYaw : rotation.yaw;
   }

   @Shadow
   @Override
   public abstract float getViewYRot(float tickDelta);

   @ModifyExpressionValue(
      method = {"Lnet/minecraft/world/entity/LivingEntity;tickHeadTurn(F)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/world/entity/LivingEntity;getYRot()F"
      )}
   )
   private float modifyHeadYaw(float originalYaw) {
      if ((Object) this != Minecraft.getInstance().player) {
         return originalYaw;
      }
      Rotation rotation = RotationUtils.getRotation();
      return rotation == null ? originalYaw : rotation.yaw;
   }

   @ModifyExpressionValue(
      method = {"Lnet/minecraft/world/entity/LivingEntity;updateFallFlyingMovement(Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/phys/Vec3;"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/world/entity/LivingEntity;getLookAngle()Lnet/minecraft/world/phys/Vec3;"
      )}
   )
   private Vec3 modifyGlidingDirection(Vec3 originalDirection) {
      if ((Object) this != Minecraft.getInstance().player || !RotationUtils.isSilentMoveFixActive()) {
         return originalDirection;
      }
      Rotation rotation = RotationUtils.getRotation();
      if (rotation == null) {
         return originalDirection;
      }
      float cosYaw = Mth.cos(-rotation.yaw * (float) (Math.PI / 180.0));
      float sinYaw = Mth.sin(-rotation.yaw * (float) (Math.PI / 180.0));
      float cosPitch = Mth.cos(rotation.pitch * (float) (Math.PI / 180.0));
      float sinPitch = Mth.sin(rotation.pitch * (float) (Math.PI / 180.0));
      return new Vec3(sinYaw * cosPitch, -sinPitch, cosYaw * cosPitch);
   }
}
