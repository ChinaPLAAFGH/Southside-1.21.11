package dev.southside.mixin.entity;

import dev.southside.Southside;
import dev.southside.event.events.EntityMoveEvent;
import dev.southside.event.events.StrafeEvent;
import dev.southside.event.events.EntityUpdateVelocityPostEvent;
import dev.southside.module.impl.combat.HitBox;
import dev.southside.module.impl.movement.NoPush;
import dev.southside.player.FakePlayerEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.entity.EntityInLevelCallback;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin({Entity.class})
public abstract class MixinEntity {
   @Shadow
   private Vec3 position;
   @Shadow
   private AABB bb;
   @Shadow
   private Vec3 deltaMovement;
   @Shadow
   private int id;
   @Shadow
   private EntityInLevelCallback levelCallback;

   @Shadow
   protected static Vec3 getInputVector(Vec3 movementInput, float speed, float yaw) {
      return null;
   }

   @Shadow
   public abstract void setBoundingBox(AABB box);

   @Shadow
   public abstract Component getName();

   @Shadow
   public abstract boolean fireImmune();

   @Redirect(
      method = {"Lnet/minecraft/world/entity/Entity;move(Lnet/minecraft/world/entity/MoverType;Lnet/minecraft/world/phys/Vec3;)V"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/world/entity/Entity;isLocalInstanceAuthoritative()Z"
      )
   )
   public boolean redirectMove(Entity entity) {
      // The new positive authority check replaces the old inverted client-control branch.
      return entity instanceof LocalPlayer || entity.isLocalInstanceAuthoritative();
   }

   @Inject(
      method = {"Lnet/minecraft/world/entity/Entity;getBoundingBox()Lnet/minecraft/world/phys/AABB;"},
      at = {@At("HEAD")},
      cancellable = true
   )
   public final void onGetBoundingBoxHead(CallbackInfoReturnable<AABB> callbackInfoReturnable) {
      HitBox hitBox = Southside.INSTANCE.getModuleManager().getModuleByClass(HitBox.class);
      if (hitBox.isEnabled()
         && Minecraft.getInstance() != null
         && Minecraft.getInstance().player != null
         && this.getId() != Minecraft.getInstance().player.getId()) {
         callbackInfoReturnable.setReturnValue(hitBox.expandBoundingBox(this.bb));
      }
   }

   @Shadow
   protected abstract AABB makeBoundingBox(Vec3 position);

   @Shadow
   public abstract Vec3 getDeltaMovement();

   @Inject(
      method = {"Lnet/minecraft/world/entity/Entity;moveRelative(FLnet/minecraft/world/phys/Vec3;)V"},
      at = {@At("TAIL")}
   )
   public void onUpdateVelocityTail(float speed, Vec3 movementInput, CallbackInfo callbackInfo) {
      Southside.INSTANCE.getEventBus().dispatch(new EntityUpdateVelocityPostEvent());
   }

   @Shadow
   public abstract AABB makeBoundingBox();

   @ModifyArgs(
      method = {"Lnet/minecraft/world/entity/Entity;push(Lnet/minecraft/world/entity/Entity;)V"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/world/entity/Entity;push(DDD)V"
      )
   )
   private void modifyPushAwayFrom(Args args, Entity entity) {
      NoPush noPush = Southside.INSTANCE.getModuleManager().getModuleByClass(NoPush.class);
      if (noPush.isEnabled()) {
         args.set(0, 0.0);
         args.set(2, 0.0);
      }

      if (entity instanceof FakePlayerEntity fakePlayerEntity && fakePlayerEntity.spawned) {
         args.set(0, 0.0);
         args.set(2, 0.0);
      }
   }

   @Shadow
   public abstract int getId();

   @Inject(
      method = {"Lnet/minecraft/world/entity/Entity;move(Lnet/minecraft/world/entity/MoverType;Lnet/minecraft/world/phys/Vec3;)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   public void onMoveHead(MoverType movementType, Vec3 movement, CallbackInfo callbackInfo) {
      EntityMoveEvent event = new EntityMoveEvent();
      Southside.INSTANCE.getEventBus().postCancellable(event);
      if (event.isCancelled()) {
         callbackInfo.cancel();
      }
   }

   @Shadow
   public abstract void setPosRaw(double x, double y, double z);

   @Shadow
   protected abstract void setRot(float yaw, float pitch);

   @Shadow
   public abstract float getYRot();

   @Shadow
   public abstract boolean isFullyFrozen();

   @Redirect(
      method = {"Lnet/minecraft/world/entity/Entity;moveRelative(FLnet/minecraft/world/phys/Vec3;)V"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/world/entity/Entity;getInputVector(Lnet/minecraft/world/phys/Vec3;FF)Lnet/minecraft/world/phys/Vec3;"
      )
   )
   public Vec3 redirectUpdateVelocity(Vec3 movementInput, float speed, float yaw) {
      if ((Entity)(Object)this == Minecraft.getInstance().player) {
         StrafeEvent event = (StrafeEvent)Southside.INSTANCE
            .getEventBus()
            .dispatch(new StrafeEvent(yaw));
         return getInputVector(movementInput, speed, event.getYaw());
      } else {
         return getInputVector(movementInput, speed, yaw);
      }
   }

   @Shadow
   protected abstract void setOldPos();
}
