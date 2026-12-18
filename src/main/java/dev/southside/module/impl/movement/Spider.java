package dev.southside.module.impl.movement;

import cc.polyfrost.oneconfig.config.options.impl.Dropdown;
import dev.southside.event.events.MotionEvent;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.orbit.EventHandler;
import net.minecraft.util.Mth;

public class Spider extends Module {
   public final Dropdown mode = new Dropdown("Mode", "Test", "Test");
   private boolean wallClimbing;

   public Spider() {
      super(Category.Movement, "Spider", "Allows you to walk on walls");
   }

   @EventHandler
   public void onMotion(MotionEvent event) {
      setSuffix(mode.getCurrentValue());
      if (mc.player == null || mc.level == null || !mode.isMode("Test")) {
         return;
      }
      if (mc.player.horizontalCollision) {
         mc.player.setSprinting(false);
         if (!wallClimbing && mc.player.onGround()) {
            wallClimbing = true;
            offsetClimbStart(event);
         }
         if (mc.player.getDeltaMovement().y <= 0.0 && wallClimbing) {
            event.setOnGround(true);
            mc.player.jumpFromGround();
         }
      } else if (mc.player.onGround()) {
         wallClimbing = false;
      }
   }

   private void offsetClimbStart(MotionEvent event) {
      float forward = mc.player.zza;
      float yaw = mc.player.getYRot() + (forward < 0.0F ? 180.0F : 0.0F);
      float turnScale = forward < 0.0F ? -0.5F : forward > 0.0F ? 0.5F : 1.0F;
      if (mc.player.xxa > 0.0F) {
         yaw -= 70.0F * turnScale;
      } else if (mc.player.xxa < 0.0F) {
         yaw += 70.0F * turnScale;
      }
      float radians = (float)Math.toRadians(yaw);
      event.setX(event.getX() - (-Mth.sin(radians) * 1.0E-4F));
      event.setZ(event.getZ() - (Mth.cos(radians) * 1.0E-4F));
   }
}
