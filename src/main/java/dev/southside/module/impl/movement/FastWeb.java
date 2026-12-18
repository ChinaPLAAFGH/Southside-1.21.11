package dev.southside.module.impl.movement;

import dev.southside.event.events.EntityCollisionEvent;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.orbit.EventHandler;
import dev.southside.utils.player.PlayerUtils;

public class FastWeb extends Module {
   public FastWeb() {
      super(Category.Movement, "FastWeb", "Fast Web");
   }

   @EventHandler
   public void onEntityCollision(EntityCollisionEvent event) {
      if (mc.player == null || mc.level == null || event.getEntity().getId() != mc.player.getId()) {
         return;
      }
      if (PlayerUtils.isMoving()) {
         double speed = PlayerUtils.onGroundTicks >= 2 ? 0.5F : 0.35F;
         double yaw = Math.toRadians(PlayerUtils.getMovementYaw());
         double x = -Math.sin(yaw);
         double z = Math.cos(yaw);
         double length = Math.sqrt(x * x + z * z);
         if (length > 0.0) {
            x /= length;
            z /= length;
         }
         mc.player.setDeltaMovement(x * speed, mc.player.getDeltaMovement().y, z * speed);
      } else {
         PlayerUtils.resetMotion();
      }
      mc.player.setDeltaMovement(mc.player.getDeltaMovement().x, mc.options.keyJump.isDown() ? 1.4 : -3.6,
         mc.player.getDeltaMovement().z);
   }
}
