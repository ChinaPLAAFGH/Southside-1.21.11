package dev.southside.mixin.network;

import dev.southside.Southside;
import dev.southside.event.Stage;
import dev.southside.event.events.AttackEntityEvent;
import dev.southside.module.impl.misc.Disabler;
import dev.southside.utils.types.Rotation;
import dev.southside.manager.PacketOrderManager;
import dev.southside.utils.rotation.RotationUtils;
import dev.southside.world.MenuIslandVisitor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({MultiPlayerGameMode.class})
public abstract class MixinClientPlayerInteractionManager {
   @Unique
   private float savedYaw;
   @Unique
   private float savedPitch;
   @Shadow
   @Final
   public Minecraft minecraft;

   @Unique
   private void applyInteractionRotation(Player playerEntity) {
      if (this.minecraft.player != null) {
         this.savedYaw = playerEntity.getYRot();
         this.savedPitch = playerEntity.getXRot();
         Rotation yawRotation = RotationUtils.getRotationSafely();
         playerEntity.setYRot(Disabler.wrapAngleTo(yawRotation.yaw, RotationUtils.getServerRotation().yaw));
         Rotation pitchRotation = RotationUtils.getRotationSafely();
         playerEntity.setXRot(pitchRotation.pitch);
         Disabler.setRotationAdjustmentsSuppressed(true);
      }
   }

   @Unique
   private void restorePlayerRotation(Player playerEntity) {
      if (this.minecraft.player != null) {
         playerEntity.setYRot(this.savedYaw);
         playerEntity.setXRot(this.savedPitch);
         Disabler.setRotationAdjustmentsSuppressed(false);
      }
   }

   @Inject(
      method = {"Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;attack(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/entity/Entity;)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void onAttackEntityHead(Player playerEntity, Entity entity, CallbackInfo callbackInfo) {
      AttackEntityEvent attackEntityEvent = new AttackEntityEvent(entity, Stage.PRE);
      Southside.INSTANCE.getEventBus().postCancellable(attackEntityEvent);
      if (attackEntityEvent.isCancelled()) {
         callbackInfo.cancel();
      }
   }

   @Inject(
      method = {"Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;ensureHasSentCarriedItem()V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void onSyncSelectedSlotHead(CallbackInfo callbackInfo) {
      if (PacketOrderManager.rightClicking) {
         callbackInfo.cancel();
      }
   }

   @Inject(
      method = {"Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;attack(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/entity/Entity;)V"},
      at = {@At("TAIL")}
   )
   private void onAttackEntityTail(Player playerEntity, Entity entity, CallbackInfo callbackInfo) {
      AttackEntityEvent attackEntityEvent = new AttackEntityEvent(entity, Stage.POST);
      Southside.INSTANCE.getEventBus().postCancellable(attackEntityEvent);
   }

   @Inject(
      method = {"Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;useItem(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/InteractionResult;"},
      at = {@At("HEAD")}
   )
   private void onInteractItemHead(Player playerEntity, InteractionHand hand, CallbackInfoReturnable<InteractionResult> callbackInfoReturnable) {
      if (Minecraft.getInstance().player == playerEntity) {
         this.applyInteractionRotation(playerEntity);
      }
   }

   /** A sneaking player right-clicking the seated menu figure gets its own reaction. */
   @Inject(
      method = {"Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;interactAt(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/EntityHitResult;Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/InteractionResult;"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void onInteractEntityAtLocationHead(Player playerEntity, Entity entity, EntityHitResult hitResult,
                                               InteractionHand hand, CallbackInfoReturnable<InteractionResult> callbackInfoReturnable) {
      if (hand != InteractionHand.MAIN_HAND || !(entity instanceof MenuIslandVisitor visitor)) {
         return;
      }
      if (!playerEntity.isShiftKeyDown()) {
         return;
      }
      MenuIslandVisitor.onTouched(visitor, playerEntity);
      callbackInfoReturnable.setReturnValue(InteractionResult.SUCCESS);
      callbackInfoReturnable.cancel();
   }

   @Inject(
      method = {"Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;useItemOn(Lnet/minecraft/client/player/LocalPlayer;Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/phys/BlockHitResult;)Lnet/minecraft/world/InteractionResult;"},
      at = {@At("HEAD")}
   )
   private void onInteractBlockHead(LocalPlayer clientPlayerEntity, InteractionHand hand, BlockHitResult blockHitResult, CallbackInfoReturnable<InteractionResult> callbackInfoReturnable) {
      if (Minecraft.getInstance().player == clientPlayerEntity) {
         this.applyInteractionRotation(clientPlayerEntity);
      }
   }

   @Inject(
      method = {"Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;useItemOn(Lnet/minecraft/client/player/LocalPlayer;Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/phys/BlockHitResult;)Lnet/minecraft/world/InteractionResult;"},
      at = {@At("RETURN")}
   )
   private void onInteractBlockReturn(LocalPlayer clientPlayerEntity, InteractionHand hand, BlockHitResult blockHitResult, CallbackInfoReturnable<InteractionResult> callbackInfoReturnable) {
      if (Minecraft.getInstance().player == clientPlayerEntity) {
         this.restorePlayerRotation(clientPlayerEntity);
      }
   }

   @Inject(
      method = {"Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;useItem(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/InteractionResult;"},
      at = {@At("RETURN")}
   )
   private void onInteractItemReturn(Player playerEntity, InteractionHand hand, CallbackInfoReturnable<InteractionResult> callbackInfoReturnable) {
      if (Minecraft.getInstance().player == playerEntity) {
         this.restorePlayerRotation(playerEntity);
      }
   }
}
