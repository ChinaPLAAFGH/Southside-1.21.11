package dev.southside.gui.hud;

import cc.polyfrost.oneconfig.hud.Hud;
import cc.polyfrost.oneconfig.libs.universal.UMatrixStack;
import net.minecraft.client.gui.GuiGraphics;

/** Share one data snapshot between Hud's size queries and draw, never between frames. */
abstract class LayoutHud<L> extends Hud {
   private transient boolean inPass, prepared;
   private transient L snapshot;

   LayoutHud(float x, float y, int alignment, float scale) {
      super(x, y, alignment, scale);
   }

   protected abstract L buildLayout(boolean preview);

   protected final L layout(boolean preview) {
      if (!inPass) return buildLayout(preview);
      if (!prepared) {
         snapshot = buildLayout(preview);
         prepared = true; // No objective/entries is a valid snapshot too.
      }
      return snapshot;
   }

   @Override
   public final void drawAll(GuiGraphics context, UMatrixStack matrices, boolean preview) {
      inPass = true;
      try {
         super.drawAll(context, matrices, preview);
      } finally {
         snapshot = null;
         prepared = inPass = false;
      }
   }
}
