package dev.southside.module.impl.movement;

import dev.southside.event.events.StrafeEvent;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.orbit.EventHandler;
import cc.polyfrost.oneconfig.internal.config.core.KeyBindHandler;
import dev.southside.utils.player.PlayerUtils;

public class Speed extends Module {
   public Speed() {
      super(Category.Movement, "Speed", "fake.", false);
   }

   @Override
   public int getRotationPriorityOffset() {
      return 0;
   }

   @Override
   public int rotationPriority() {
      return getRotationPriorityOffset();
   }

   @EventHandler
   public void onStrafe(StrafeEvent event) {
      if (mc.player == null || mc.level == null) {
         return;
      }
      if (mc.player.onGround()) {
         mc.player.jumpFromGround();
      }
      mc.options.keyShift.setDown(PlayerUtils.offGroundTicks >= 2
         && PlayerUtils.offGroundTicks % 2 == 0 && !mc.player.onGround());
   }

   @Override
   public void onDisable() {
      mc.options.keyShift.setDown(KeyBindHandler.isPhysicallyPressed(mc.options.keyShift));
   }
}
