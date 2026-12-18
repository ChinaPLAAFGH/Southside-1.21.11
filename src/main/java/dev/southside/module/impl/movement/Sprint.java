package dev.southside.module.impl.movement;

import dev.southside.event.Stage;
import dev.southside.orbit.EventHandler;
import dev.southside.event.events.TickEvent;
import dev.southside.module.Category;
import dev.southside.module.Module;

public class Sprint extends Module {
   public Sprint() {
      super(Category.Movement, "Sprint", "自动疾跑", true);
   }

   @EventHandler
   public void onTick(TickEvent event) {
      if (!event.getState().equals(Stage.POST)) {
         Module.minecraftClient.options.keySprint.setDown(true);
         Module.minecraftClient.options.toggleSprint.set(false);
      }
   }
}
