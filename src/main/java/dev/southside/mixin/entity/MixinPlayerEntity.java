package dev.southside.mixin.entity;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import dev.southside.Southside;
import dev.southside.event.events.PlayerEntityTickEvent;
import dev.southside.module.impl.combat.KillAura;
import dev.southside.module.impl.movement.KeepSprint;
import dev.southside.module.impl.render.OldHitting;
import dev.southside.utils.rotation.RotationUtils;
import dev.southside.utils.types.Rotation;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin({Player.class})
public abstract class MixinPlayerEntity extends Entity {
   @Inject(
      method = {"Lnet/minecraft/world/entity/player/Player;getCurrentItemAttackStrengthDelay()F"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void onGetAttackCooldownProgressPerTickHead(CallbackInfoReturnable<Float> callbackInfo) {
      if (Southside.INSTANCE.getModuleManager().getModuleByClass(OldHitting.class).isEnabled()) {
         callbackInfo.setReturnValue(1.0F);
      }
   }

   @ModifyArgs(
      method = {"Lnet/minecraft/world/entity/player/Player;causeExtraKnockback(Lnet/minecraft/world/entity/Entity;FLnet/minecraft/world/phys/Vec3;)V"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/world/entity/player/Player;setDeltaMovement(Lnet/minecraft/world/phys/Vec3;)V"
      )
   )
   private void preserveAttackVelocity(Args args) {
      if ((Object) this == Minecraft.getInstance().player && KeepSprint.shouldKeepSprint()) {
         args.set(0, this.getDeltaMovement());
      }
   }

   @ModifyExpressionValue(
      method = {"Lnet/minecraft/world/entity/player/Player;causeExtraKnockback(Lnet/minecraft/world/entity/Entity;FLnet/minecraft/world/phys/Vec3;)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/world/entity/player/Player;getYRot()F"
      )}
   )
   private float modifyAttackYaw(float originalYaw) {
      if ((Object) this != Minecraft.getInstance().player || !RotationUtils.isSilentMoveFixActive()) {
         return originalYaw;
      }
      Rotation rotation = RotationUtils.getRotation();
      return rotation == null ? originalYaw : rotation.yaw;
   }

   public MixinPlayerEntity(EntityType<?> entityType, Level world) {
      super(entityType, world);
   }

   @ModifyArgs(
      method = {"Lnet/minecraft/world/entity/player/Player;causeExtraKnockback(Lnet/minecraft/world/entity/Entity;FLnet/minecraft/world/phys/Vec3;)V"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/world/entity/player/Player;setSprinting(Z)V"
      )
   )
   private void preserveSprintState(Args args) {
      if ((Object) this == Minecraft.getInstance().player
         && (KeepSprint.shouldKeepSprint() || KillAura.keepSprint.getValue())) {
         args.set(0, true);
      }
   }

   @Inject(
      method = {"Lnet/minecraft/world/entity/player/Player;getAttackStrengthScale(F)F"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void onGetAttackCooldownProgressHead(float tickDelta, CallbackInfoReturnable<Float> callbackInfo) {
      if (Southside.INSTANCE.getModuleManager().getModuleByClass(OldHitting.class).isEnabled()) {
         callbackInfo.setReturnValue(1.0F);
      }
   }

   @Inject(
      method = {"Lnet/minecraft/world/entity/player/Player;tick()V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void onTickHead(CallbackInfo callbackInfo) {
      PlayerEntityTickEvent playerEntityTickEvent = new PlayerEntityTickEvent();
      Southside.INSTANCE.getEventBus().postCancellable(playerEntityTickEvent);
      if (playerEntityTickEvent.isCancelled()) {
         callbackInfo.cancel();
      }
   }

   @WrapWithCondition(
      method = {"Lnet/minecraft/world/entity/player/Player;causeExtraKnockback(Lnet/minecraft/world/entity/Entity;FLnet/minecraft/world/phys/Vec3;)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/world/entity/player/Player;setSprinting(Z)V",
         ordinal = 0
      )}
   )
   private boolean shouldSetSprintingAfterAttack(Player player, boolean sprinting) {
      return (Object) this != Minecraft.getInstance().player || !KeepSprint.shouldKeepSprint() || sprinting;
   }

   @WrapWithCondition(
      method = {"Lnet/minecraft/world/entity/player/Player;causeExtraKnockback(Lnet/minecraft/world/entity/Entity;FLnet/minecraft/world/phys/Vec3;)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/world/entity/player/Player;setDeltaMovement(Lnet/minecraft/world/phys/Vec3;)V",
         ordinal = 0
      )}
   )
   private boolean shouldApplyAttackVelocity(Player player, Vec3 velocity) {
      return !((Object) this == Minecraft.getInstance().player && KeepSprint.shouldKeepSprint());
   }
}
