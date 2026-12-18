package dev.southside.event.events;

import net.minecraft.client.gui.GuiGraphics;

public class Render2DEvent {
   public GuiGraphics drawContext;
   public float tickDelta;

   public Render2DEvent(GuiGraphics drawContext, float tickDelta) {
      this.drawContext = drawContext;
      this.tickDelta = tickDelta;
   }

   public GuiGraphics getDrawContext() {
      return this.drawContext;
   }

   public float getTickDelta() {
      return this.tickDelta;
   }
}
