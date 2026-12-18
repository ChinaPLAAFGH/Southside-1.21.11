package dev.southside.utils;

import dev.southside.utils.player.PlayerInputState;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.phys.Vec3;

public class ItemUseUtil {
   public static Vec3 applyHorizontalFriction(Vec3 velocity, double speed, double blendFactor, boolean moving, float yaw) {
      if (!moving) {
         return new Vec3(0.0, velocity.y, 0.0);
      }
      double retainedX = velocity.x * (1.0 - blendFactor);
      double retainedZ = velocity.z * (1.0 - blendFactor);
      double acceleration = speed * blendFactor;
      double yawRadians = Math.toRadians(yaw);
      double x = -Math.sin(yawRadians) * acceleration + retainedX;
      double z = Math.cos(yawRadians) * acceleration + retainedZ;
      return new Vec3(x, velocity.y, z);
   }

   public static boolean isConsumableAction(ItemUseAnimation action) {
      return action == ItemUseAnimation.EAT || action == ItemUseAnimation.DRINK || action == ItemUseAnimation.BOW || action == ItemUseAnimation.CROSSBOW;
   }

   public static boolean isChargedCrossbow(ItemStack stack) {
      return stack != null && stack.getItem() instanceof CrossbowItem && CrossbowItem.isCharged(stack);
   }

   public static float applyMovementYaw(float yaw, PlayerInputState input) {
      boolean forward = input.isForward() && !input.isBackward();
      boolean backward = input.isBackward() && !input.isForward();
      boolean left = input.isLeft() && !input.isRight();
      boolean right = input.isRight() && !input.isLeft();

      float movementYaw = yaw;
      float sidewaysFactor = 1.0F;
      if (backward) {
         movementYaw = yaw + 180.0F;
         sidewaysFactor = -0.5F;
      } else if (forward) {
         sidewaysFactor = 0.5F;
      }
      if (left) {
         movementYaw -= 90.0F * sidewaysFactor;
      }
      if (right) {
         movementYaw += 90.0F * sidewaysFactor;
      }
      return movementYaw;
   }

   public static boolean hasUsableBothHands() {
      if (MinecraftInstance.client.player == null) {
         return false;
      }
      ItemStack mainHand = MinecraftInstance.client.player.getMainHandItem();
      ItemStack offHand = MinecraftInstance.client.player.getOffhandItem();
      return !mainHand.isEmpty() && !offHand.isEmpty()
         && (mainHand.getItem() == offHand.getItem()
            || isConsumableAction(mainHand.getUseAnimation()) && isConsumableAction(offHand.getUseAnimation()));
   }

   public static boolean isRangedUseAction(ItemUseAnimation action) {
      return action == ItemUseAnimation.BOW || action == ItemUseAnimation.CROSSBOW || action == ItemUseAnimation.SPEAR;
   }
}
