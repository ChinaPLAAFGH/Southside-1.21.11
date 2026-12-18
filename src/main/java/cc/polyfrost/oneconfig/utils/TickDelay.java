package cc.polyfrost.oneconfig.utils;

import cc.polyfrost.oneconfig.events.EventManager;
import dev.southside.event.Stage;
import dev.southside.orbit.EventHandler;
import dev.southside.event.events.TickEvent;

public class TickDelay {
   private final Runnable runnable;
   private int ticksRemaining;

   public TickDelay(Runnable runnable, int ticks) {
      if (ticks < 1) {
         runnable.run();
      } else {
         EventManager.INSTANCE.register(this);
         this.ticksRemaining = ticks;
      }

      this.runnable = runnable;
   }

   @EventHandler
   public void onTick(TickEvent event) {
      if (event.getState() == Stage.PRE) {
         if (this.ticksRemaining < 1) {
            this.runnable.run();
            EventManager.INSTANCE.unregister(this);
         }

         this.ticksRemaining--;
      }
   }
}
