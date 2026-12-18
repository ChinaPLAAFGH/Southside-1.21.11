package dev.southside.module.impl.render;

import cc.polyfrost.oneconfig.config.options.impl.Dropdown;
import cc.polyfrost.oneconfig.config.options.impl.Slider;
import dev.southside.event.Stage;
import dev.southside.event.events.AttackEntityEvent;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.orbit.EventHandler;

public class CriticalParticle extends Module {
   public final Dropdown mode = new Dropdown("Mode", "Both", "Crit", "Enchant", "Both");
   public final Slider multiplier = new Slider("Multiplier", 1, 1, 10, 1);

   public CriticalParticle() {
      super(Category.Render, "CriticalParticle", "每次攻击显示暴击/击打粒子");
   }

   @EventHandler
   public void onAttackEntity(AttackEntityEvent event) {
      if (event.phase != Stage.POST || event.entity == null || mc.player == null || mc.level == null) {
         return;
      }
      boolean critical = mode.isMode("Crit") || mode.isMode("Both");
      boolean enchanted = mode.isMode("Enchant") || mode.isMode("Both");
      for (int particle = 0; particle < multiplier.getValue().intValue(); particle++) {
         if (critical) {
            mc.player.crit(event.entity);
         }
         if (enchanted) {
            mc.player.magicCrit(event.entity);
         }
      }
   }
}
