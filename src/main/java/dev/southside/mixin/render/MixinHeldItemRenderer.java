package dev.southside.mixin.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.southside.Southside;
import dev.southside.event.events.UpdateHeldItemEvent;
import dev.southside.module.impl.render.OldHitting;
import dev.southside.render.LegacyBlockingAnimation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.EggItem;
import net.minecraft.world.item.EnderpearlItem;
import net.minecraft.world.item.ExperienceBottleItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.LingeringPotionItem;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.SnowballItem;
import net.minecraft.world.item.SplashPotionItem;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({ItemInHandRenderer.class})
public abstract class MixinHeldItemRenderer {
   @Shadow
   @Final
   private Minecraft minecraft;
   @Shadow
   private ItemStack offHandItem;

   @Shadow
   public abstract void renderItem(
      LivingEntity entity, ItemStack stack, ItemDisplayContext mode,
      PoseStack matrices, SubmitNodeCollector vertexConsumers, int light
   );

   @Inject(
      method = {"Lnet/minecraft/client/renderer/ItemInHandRenderer;renderArmWithItem(Lnet/minecraft/client/player/AbstractClientPlayer;FFLnet/minecraft/world/InteractionHand;FLnet/minecraft/world/item/ItemStack;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;I)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void onRenderFirstPersonItemHead(
      AbstractClientPlayer player, float tickDelta, float pitch, InteractionHand hand, float swingProgress,
      ItemStack stack, float equipProgress, PoseStack matrices, SubmitNodeCollector vertexConsumers,
      int light, CallbackInfo callbackInfo
   ) {
      if (player.isScoping()) {
         return;
      }

      OldHitting oldHitting = Southside.INSTANCE.getModuleManager().getModuleByClass(OldHitting.class);
      boolean mainHand = hand == InteractionHand.MAIN_HAND;
      HumanoidArm arm = mainHand ? player.getMainArm() : player.getMainArm().getOpposite();
      boolean rightArm = arm == HumanoidArm.RIGHT;
      int armDirection = rightArm ? 1 : -1;

      matrices.pushPose();
      if (stack.isEmpty()) {
         if (mainHand && !player.isInvisible()) {
            this.renderPlayerArm(matrices, vertexConsumers, light, equipProgress, swingProgress, arm);
         }
      } else if (stack.has(DataComponents.MAP_ID)) {
         if (mainHand && this.offHandItem.isEmpty()) {
            this.renderTwoHandedMap(matrices, vertexConsumers, light, pitch, equipProgress, swingProgress);
         } else {
            this.renderOneHandedMap(matrices, vertexConsumers, light, equipProgress, arm, swingProgress, stack);
         }
      } else {
         if (stack.is(Items.CROSSBOW)) {
            this.applyCrossbowTransform(player, hand, stack, tickDelta, swingProgress, equipProgress, matrices, arm);
         } else if (this.shouldRenderLegacyBlocking(player, mainHand, stack, oldHitting)) {
            oldHitting.applyModeTransform(matrices, armDirection, equipProgress, swingProgress, arm);
         } else {
            if (oldHitting.isEnabled() && mainHand) {
               matrices.translate(oldHitting.mouseXOffset.asDouble(), oldHitting.mouseYOffset.asDouble(), oldHitting.mouseZOffset.asDouble());
            }

            if (player.isUsingItem() && player.getUseItemRemainingTicks() > 0 && player.getUsedItemHand() == hand) {
               this.applyItemUseTransform(player, stack, arm, tickDelta, swingProgress, equipProgress, matrices, oldHitting);
            } else if (player.isAutoSpinAttack()) {
               this.applyItemArmTransform(matrices, arm, equipProgress);
               matrices.translate(armDirection * -0.4F, 0.8F, 0.3F);
               matrices.mulPose(Axis.YP.rotationDegrees(armDirection * 65.0F));
               matrices.mulPose(Axis.ZP.rotationDegrees(armDirection * -85.0F));
            } else {
               this.swingArm(swingProgress, equipProgress, matrices, armDirection, arm);
            }
         }

         ItemDisplayContext mode = rightArm ? ItemDisplayContext.FIRST_PERSON_RIGHT_HAND : ItemDisplayContext.FIRST_PERSON_LEFT_HAND;
         this.renderItem(player, stack, mode, matrices, vertexConsumers, light);
      }
      matrices.popPose();
      callbackInfo.cancel();
   }

   @Unique
   private boolean hasOffHandProjectileOrPotion(AbstractClientPlayer player) {
      ItemStack stack = player.getOffhandItem();
      return !stack.isEmpty()
         && (stack.getItem() instanceof SnowballItem
            || stack.getItem() instanceof EggItem
            || stack.getItem() instanceof EnderpearlItem
            || stack.getItem() instanceof ExperienceBottleItem
            || stack.getItem() instanceof PotionItem
            || stack.getItem() instanceof LingeringPotionItem
            || stack.getItem() instanceof SplashPotionItem);
   }

   @Unique
   private boolean shouldRenderLegacyBlocking(AbstractClientPlayer player, boolean mainHand, ItemStack stack, OldHitting oldHitting) {
      boolean offHandProjectile = this.hasOffHandProjectileOrPotion(player);
      boolean mainHandConsumable = player.getMainHandItem().getUseAnimation() == ItemUseAnimation.EAT
         || player.getMainHandItem().getUseAnimation() == ItemUseAnimation.DRINK;
      boolean offHandConsumable = player.getOffhandItem().getUseAnimation() == ItemUseAnimation.EAT
         || player.getOffhandItem().getUseAnimation() == ItemUseAnimation.DRINK;
      boolean blocking = false;
      if (mainHand) {
         blocking = LegacyBlockingAnimation.isActive()
            || this.minecraft.options.keyUse.isDown()
               && player.containerMenu == player.inventoryMenu
               && !offHandProjectile
               && !(mainHandConsumable && player.getUsedItemHand() == InteractionHand.MAIN_HAND)
               && !(offHandConsumable && player.getUsedItemHand() == InteractionHand.OFF_HAND);
      }

      boolean blockingItem = dev.southside.utils.ItemKinds.isSword(stack.getItem());
      if (oldHitting.axeItemTransform.getValue()) {
         blockingItem = dev.southside.utils.ItemKinds.isSword(stack.getItem()) || stack.getItem() instanceof AxeItem;
      }
      return oldHitting.isEnabled() && blockingItem && blocking;
   }

   @Unique
   private void applyCrossbowTransform(
      AbstractClientPlayer player, InteractionHand hand, ItemStack stack, float tickDelta,
      float swingProgress, float equipProgress, PoseStack matrices, HumanoidArm arm
   ) {
      int armDirection = arm == HumanoidArm.RIGHT ? 1 : -1;
      boolean charged = CrossbowItem.isCharged(stack);
      if (player.isUsingItem() && player.getUseItemRemainingTicks() > 0 && player.getUsedItemHand() == hand) {
         this.applyItemArmTransform(matrices, arm, equipProgress);
         matrices.translate(armDirection * -0.4785682F, -0.094387F, 0.05731531F);
         matrices.mulPose(Axis.XP.rotationDegrees(-11.935F));
         matrices.mulPose(Axis.YP.rotationDegrees(armDirection * 65.3F));
         matrices.mulPose(Axis.ZP.rotationDegrees(armDirection * -9.785F));
         float useTicks = (float)stack.getUseDuration(player) - ((float)player.getUseItemRemainingTicks() - tickDelta + 1.0F);
         float chargeProgress = useTicks / (float)CrossbowItem.getChargeDuration(stack, player);
         if (chargeProgress > 1.0F) {
            chargeProgress = 1.0F;
         }
         this.applyChargeShake(matrices, useTicks, chargeProgress);
         matrices.translate(chargeProgress * 0.0F, chargeProgress * 0.0F, chargeProgress * 0.04F);
         matrices.scale(1.0F, 1.0F, 1.0F + chargeProgress * 0.2F);
         matrices.mulPose(Axis.YN.rotationDegrees(armDirection * 45.0F));
      } else {
         this.swingArm(swingProgress, equipProgress, matrices, armDirection, arm);
         if (charged && swingProgress < 0.001F && hand == InteractionHand.MAIN_HAND) {
            matrices.translate(armDirection * -0.641864F, 0.0F, 0.0F);
            matrices.mulPose(Axis.YP.rotationDegrees(armDirection * 10.0F));
         }
      }
   }

   @Unique
   private void applyItemUseTransform(
      AbstractClientPlayer player, ItemStack stack, HumanoidArm arm, float tickDelta,
      float swingProgress, float equipProgress, PoseStack matrices, OldHitting oldHitting
   ) {
      int armDirection = arm == HumanoidArm.RIGHT ? 1 : -1;
      ItemUseAnimation action = stack.getUseAnimation();
      if (action == ItemUseAnimation.NONE) {
         this.applyItemArmTransform(matrices, arm, equipProgress);
      } else if (action == ItemUseAnimation.EAT || action == ItemUseAnimation.DRINK) {
         this.applyConsumableTransform(player, stack, arm, tickDelta, swingProgress, equipProgress, matrices, oldHitting);
      } else if (action == ItemUseAnimation.BLOCK) {
         this.applyItemArmTransform(matrices, arm, equipProgress);
         if (!(stack.getItem() instanceof ShieldItem)) {
            matrices.translate(armDirection * -0.14142136F, 0.08F, 0.14142136F);
            matrices.mulPose(Axis.XP.rotationDegrees(-102.25F));
            matrices.mulPose(Axis.YP.rotationDegrees(armDirection * 13.365F));
            matrices.mulPose(Axis.ZP.rotationDegrees(armDirection * 78.05F));
         }
      } else if (action == ItemUseAnimation.BOW) {
         this.applyBowTransform(player, stack, arm, tickDelta, equipProgress, matrices);
      } else if (action == ItemUseAnimation.SPEAR) {
         this.applySpearTransform(player, stack, arm, tickDelta, equipProgress, matrices);
      } else if (action == ItemUseAnimation.BRUSH) {
         this.applyBrushTransform(matrices, tickDelta, arm, stack, player, equipProgress);
      } else if (action == ItemUseAnimation.BUNDLE) {
         this.swingArm(swingProgress, equipProgress, matrices, armDirection, arm);
      }
   }

   @Unique
   private void applyBowTransform(AbstractClientPlayer player, ItemStack stack, HumanoidArm arm, float tickDelta, float equipProgress, PoseStack matrices) {
      int armDirection = arm == HumanoidArm.RIGHT ? 1 : -1;
      this.applyItemArmTransform(matrices, arm, equipProgress);
      matrices.translate(armDirection * -0.2785682F, 0.18344387F, 0.15731531F);
      matrices.mulPose(Axis.XP.rotationDegrees(-13.935F));
      matrices.mulPose(Axis.YP.rotationDegrees(armDirection * 35.3F));
      matrices.mulPose(Axis.ZP.rotationDegrees(armDirection * -9.785F));
      float useTicks = (float)stack.getUseDuration(player) - ((float)player.getUseItemRemainingTicks() - tickDelta + 1.0F);
      float chargeProgress = useTicks / 20.0F;
      chargeProgress = (chargeProgress * chargeProgress + chargeProgress * 2.0F) / 3.0F;
      if (chargeProgress > 1.0F) {
         chargeProgress = 1.0F;
      }
      this.applyChargeShake(matrices, useTicks, chargeProgress);
      matrices.translate(chargeProgress * 0.0F, chargeProgress * 0.0F, chargeProgress * 0.04F);
      matrices.scale(1.0F, 1.0F, 1.0F + chargeProgress * 0.2F);
      matrices.mulPose(Axis.YN.rotationDegrees(armDirection * 45.0F));
   }

   @Unique
   private void applySpearTransform(AbstractClientPlayer player, ItemStack stack, HumanoidArm arm, float tickDelta, float equipProgress, PoseStack matrices) {
      int armDirection = arm == HumanoidArm.RIGHT ? 1 : -1;
      this.applyItemArmTransform(matrices, arm, equipProgress);
      matrices.translate(armDirection * -0.5F, 0.7F, 0.1F);
      matrices.mulPose(Axis.XP.rotationDegrees(-55.0F));
      matrices.mulPose(Axis.YP.rotationDegrees(armDirection * 35.3F));
      matrices.mulPose(Axis.ZP.rotationDegrees(armDirection * -9.785F));
      float useTicks = (float)stack.getUseDuration(player) - ((float)player.getUseItemRemainingTicks() - tickDelta + 1.0F);
      float chargeProgress = useTicks / 10.0F;
      if (chargeProgress > 1.0F) {
         chargeProgress = 1.0F;
      }
      this.applyChargeShake(matrices, useTicks, chargeProgress);
      matrices.translate(0.0F, 0.0F, chargeProgress * 0.2F);
      matrices.scale(1.0F, 1.0F, 1.0F + chargeProgress * 0.2F);
      matrices.mulPose(Axis.YN.rotationDegrees(armDirection * 45.0F));
   }

   @Unique
   private void applyChargeShake(PoseStack matrices, float useTicks, float chargeProgress) {
      if (chargeProgress > 0.1F) {
         float wave = Mth.sin((useTicks - 0.1F) * 1.3F);
         float shake = wave * (chargeProgress - 0.1F);
         matrices.translate(shake * 0.0F, shake * 0.004F, shake * 0.0F);
      }
   }

   @Unique
   private void applyConsumableTransform(
      AbstractClientPlayer player, ItemStack stack, HumanoidArm arm, float tickDelta,
      float swingProgress, float equipProgress, PoseStack matrices, OldHitting oldHitting
   ) {
      boolean legacyAnimation = oldHitting.isEnabled();
      if (legacyAnimation && swingProgress != 0.0F) {
         int armDirection = arm == HumanoidArm.RIGHT ? 1 : -1;
         matrices.translate((double)armDirection * 0.56, -0.52 + (double)equipProgress * -0.6, -0.72);
         float swing = Mth.sin(swingProgress * swingProgress * (float)Math.PI);
         matrices.mulPose(Axis.YN.rotationDegrees(swing * 20.0F));
         matrices.mulPose(Axis.ZN.rotationDegrees(swing * 20.0F));
         matrices.mulPose(Axis.XN.rotationDegrees(swing * 80.0F));
         matrices.translate(-0.8F, 0.2F, 0.0F);
         matrices.mulPose(Axis.YP.rotationDegrees(30.0F));
         matrices.mulPose(Axis.XP.rotationDegrees(-80.0F));
         matrices.mulPose(Axis.YP.rotationDegrees(60.0F));
         matrices.scale(1.4F, 1.4F, 1.4F);
      } else {
         this.applyEatTransform(matrices, tickDelta, arm, stack, player);
         this.applyItemArmTransform(matrices, arm, equipProgress);
         if (legacyAnimation) {
            this.applyConsumableSwingTransform(matrices, swingProgress);
         }
      }
   }

   @Unique
   private void applyConsumableSwingTransform(PoseStack matrices, float swingProgress) {
      float squaredSwing = Mth.sin(swingProgress * swingProgress * (float)Math.PI);
      float rootedSwing = Mth.sin(Mth.sqrt(swingProgress) * (float)Math.PI);
      matrices.mulPose(Axis.YP.rotationDegrees(squaredSwing * -20.0F));
      matrices.mulPose(Axis.ZP.rotationDegrees(rootedSwing * -20.0F));
      matrices.mulPose(Axis.XP.rotationDegrees(rootedSwing * -80.0F));
   }

   @Shadow
   protected abstract void renderTwoHandedMap(PoseStack matrices, SubmitNodeCollector vertexConsumers, int light, float pitch, float equipProgress, float swingProgress);

   @Shadow protected abstract void swingArm(float swingProgress, PoseStack matrices, int armDirection, HumanoidArm arm);
   @Unique private void swingArm(float swingProgress, float equipProgress, PoseStack matrices, int armDirection, HumanoidArm arm) {
      applyItemArmTransform(matrices, arm, equipProgress);
      swingArm(swingProgress, matrices, armDirection, arm);
   }

   @Shadow
   protected abstract void applyEatTransform(PoseStack matrices, float tickDelta, HumanoidArm arm, ItemStack stack, Player player);

   @Shadow
   protected abstract void applyItemArmTransform(PoseStack matrices, HumanoidArm arm, float equipProgress);

   @Redirect(
      method = {"Lnet/minecraft/client/renderer/ItemInHandRenderer;tick()V"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/player/LocalPlayer;getMainHandItem()Lnet/minecraft/world/item/ItemStack;"
      )
   )
   public ItemStack redirectUpdateMainHandItem(LocalPlayer player) {
      UpdateHeldItemEvent event = new UpdateHeldItemEvent(InteractionHand.MAIN_HAND, player.getMainHandItem());
      if (player == Minecraft.getInstance().player) {
         Southside.INSTANCE.getEventBus().postCancellable(event);
      }
      return event.getItemStack();
   }

   @Shadow protected abstract void applyBrushTransform(PoseStack matrices, float tickDelta, HumanoidArm arm, Player player);
   @Unique private void applyBrushTransform(PoseStack matrices, float tickDelta, HumanoidArm arm, ItemStack stack, Player player, float equipProgress) {
      applyItemArmTransform(matrices, arm, equipProgress);
      applyBrushTransform(matrices, tickDelta, arm, player);
   }

   @Redirect(
      method = {"Lnet/minecraft/client/renderer/ItemInHandRenderer;tick()V"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/player/LocalPlayer;getOffhandItem()Lnet/minecraft/world/item/ItemStack;"
      )
   )
   public ItemStack redirectUpdateOffHandItem(LocalPlayer player) {
      UpdateHeldItemEvent event = new UpdateHeldItemEvent(InteractionHand.OFF_HAND, player.getOffhandItem());
      if (player == Minecraft.getInstance().player) {
         Southside.INSTANCE.getEventBus().postCancellable(event);
      }
      return event.getItemStack();
   }

   @Shadow
   protected abstract void renderPlayerArm(PoseStack matrices, SubmitNodeCollector vertexConsumers, int light, float equipProgress, float swingProgress, HumanoidArm arm);

   @Shadow
   protected abstract void renderOneHandedMap(PoseStack matrices, SubmitNodeCollector vertexConsumers, int light, float equipProgress, HumanoidArm arm, float swingProgress, ItemStack stack);
}
