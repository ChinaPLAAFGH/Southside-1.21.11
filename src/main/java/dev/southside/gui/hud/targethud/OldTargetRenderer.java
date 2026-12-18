package dev.southside.gui.hud.targethud;

import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import dev.southside.gui.animation.AnimatedFloat;
import dev.southside.module.impl.client.Theme;
import java.awt.Color;
import java.math.BigDecimal;
import java.math.RoundingMode;
import net.minecraft.client.player.AbstractClientPlayer;

public class OldTargetRenderer {
   public final AnimatedFloat offsetAnimation = new AnimatedFloat(3.0F, 0.0F);
   public AbstractClientPlayer player;

   public OldTargetRenderer(AbstractClientPlayer player) {
      this.player = player;
   }

   public void render(long vg, float scale, float x, float y) {
      if (offsetAnimation.getValue() < -(40.0F * scale)) {
         return;
      }

      float top = offsetAnimation.getValue() + y;
      double health = player.getHealth();
      String name = player.getGameProfile().name();
      double roundedHealth = new BigDecimal(health).setScale(1, RoundingMode.HALF_UP).doubleValue();
      String text = name + " " + roundedHealth + " HP";
      NanoVGHelper renderer = NanoVGHelper.INSTANCE;
      float fontSize = 28.0F * scale;
      float padding = 8.0F * scale;
      float textWidth = renderer.getTextWidth(vg, text, fontSize, Fonts.SEMIBOLD);
      float lineHeight = renderer.getTextHeight(vg, fontSize, Fonts.SEMIBOLD);
      float width = padding * 2.0F + textWidth;
      float height = lineHeight + padding * 2.0F;
      renderer.drawRoundedRect(vg, x, top, width, height, new Color(0, 0, 0, 100).getRGB(), 8.0F * scale);
      renderer.drawDropShadow(vg, x, top, width, height, 10.0F, 0.01F, 8.0F * scale, new Color(0, 0, 0, 80));
      float textX = x + padding;
      float textY = top + padding + lineHeight / 2.0F;
      renderer.drawText(vg, text, textX, textY, Theme.getColor(0).getRGB(), fontSize, Fonts.SEMIBOLD);
   }
}
