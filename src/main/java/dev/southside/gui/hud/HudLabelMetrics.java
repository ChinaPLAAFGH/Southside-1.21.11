package dev.southside.gui.hud;

import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Font;
import net.minecraft.client.Minecraft;

/** A last-value cache owned by one HUD label, not a global cache of dynamic strings. */
public final class HudLabelMetrics {
   private long context;
   private String text;
   private Font font;
   private float size, width, height;
   private int guiScale;

   public void measure(long vg, String label, float fontSize, Font face) {
      int scale = Minecraft.getInstance().getWindow().getGuiScale();
      if (context == vg && font == face && size == fontSize && guiScale == scale && label.equals(text)) return;
      width = NanoVGHelper.INSTANCE.getTextWidth(vg, label, fontSize, face);
      height = NanoVGHelper.INSTANCE.getTextHeight(vg, fontSize, face);
      context = vg;
      font = face;
      size = fontSize;
      guiScale = scale;
      text = label;
   }

   public float width() { return width; }
   public float height() { return height; }
}
