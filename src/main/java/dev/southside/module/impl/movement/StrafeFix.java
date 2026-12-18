package dev.southside.module.impl.movement;

import dev.southside.module.Category;
import dev.southside.module.Module;
import cc.polyfrost.oneconfig.config.options.impl.Switch;
import cc.polyfrost.oneconfig.config.options.impl.Dropdown;
import dev.southside.utils.rotation.MoveFixMode;

public class StrafeFix extends Module {
   public final Dropdown mode = new Dropdown("Mode", "Silent", "Silent", "Strict", "Off");
   public final Switch targetStrafe = new Switch("Target Strafe", false);

   public StrafeFix() {
      super(Category.Movement, "StrafeFix", "MOVEFIX ", true);
   }

   public MoveFixMode resolveMoveFixMode() {
      String currentValue = this.mode.getCurrentValue();
      if (currentValue.equals("Silent") && this.targetStrafe.getValue()) {
         if (mc.options != null && mc.options.keyJump.isDown()) {
            return MoveFixMode.Strict;
         }
      }
      return switch (currentValue) {
         case "Silent" -> MoveFixMode.Silent;
         case "Strict" -> MoveFixMode.Strict;
         default -> MoveFixMode.Off;
      };
   }
}
