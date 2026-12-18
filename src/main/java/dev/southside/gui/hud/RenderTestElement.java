package dev.southside.gui.hud;

import cc.polyfrost.oneconfig.hud.Hud;
import cc.polyfrost.oneconfig.libs.universal.UMatrixStack;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import net.minecraft.client.gui.GuiGraphics;

public class RenderTestElement extends Hud {
   public RenderTestElement(float x, float y, float scale) {
      super(x, y, 1, scale);
   }

   @Override
   public void draw(GuiGraphics context, UMatrixStack matrixStack, float x, float y, float scale, boolean preview) {
      NanoVGHelper renderer = NanoVGHelper.INSTANCE;
      renderer.setupAndDraw(true, vg -> renderer.fillRoundedRect(vg, x, y,
         getWidth(scale, preview), getHeight(scale, preview), 0xC80000FF, 40.0F));
   }

   @Override
   public float getHeight(float scale, boolean preview) {
      return 200.0F * scale;
   }

   @Override
   public float getWidth(float scale, boolean preview) {
      return 400.0F * scale;
   }
}
