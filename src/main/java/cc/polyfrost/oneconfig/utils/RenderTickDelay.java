package cc.polyfrost.oneconfig.utils;

import cc.polyfrost.oneconfig.events.EventManager;
import dev.southside.event.Stage;
import dev.southside.orbit.EventHandler;
import cc.polyfrost.oneconfig.events.event.RenderEvent;

public class RenderTickDelay {
   private final Runnable runnable;
   private int framesRemaining;

   @EventHandler
   public void onClientRender(RenderEvent clientRenderEvent) {
      if (clientRenderEvent.phase == Stage.PRE) {
         if (this.framesRemaining < 1) {
            this.runnable.run();
            EventManager.INSTANCE.unregister(this);
         }

         this.framesRemaining--;
      }
   }

   public RenderTickDelay(Runnable runnable) {
      EventManager.INSTANCE.register(this);
      this.framesRemaining = 1;
      this.runnable = runnable;
   }
}
