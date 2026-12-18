package dev.southside.event.events;

import net.minecraft.client.gui.GuiGraphics;

/** Screen-space world markers drawn beneath both the vanilla and client HUD. */
public final class RenderWorldOverlayEvent extends Render2DEvent {
   public RenderWorldOverlayEvent(GuiGraphics drawContext, float tickDelta) {
      super(drawContext, tickDelta);
   }
}
