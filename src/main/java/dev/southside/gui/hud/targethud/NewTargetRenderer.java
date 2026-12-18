package dev.southside.gui.hud.targethud;

import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import dev.southside.gui.animation.AnimatedFloat;
import net.minecraft.client.player.AbstractClientPlayer;

public class NewTargetRenderer {
   private static final float WIDTH = 280.0F;
   private static final float HEIGHT = 88.0F;
   public final AnimatedFloat offsetAnimation = new AnimatedFloat(3.0F, 0.0F);
   public final AnimatedFloat healthAnimation = new AnimatedFloat(4.0F, 1.0F);
   public AbstractClientPlayer player;

   public NewTargetRenderer(AbstractClientPlayer player) {
      this.player = player;
   }

   public void render(long vg, float scale, float x, float y) {
      if (offsetAnimation.getValue() < -(HEIGHT * scale)) {
         return;
      }

      float renderY = y + offsetAnimation.getValue();
      float width = WIDTH * scale;
      float height = HEIGHT * scale;
      float radius = 16.0F * scale;
      float padding = 18.0F * scale;
      NanoVGHelper renderer = NanoVGHelper.INSTANCE;
      renderer.drawRoundedRect(vg, x, renderY, width, height, 0x33000000, radius);
      renderer.drawRoundedRect(vg, x + scale, renderY + scale, width - 2.0F * scale,
         height - 2.0F * scale, 0x2D08090E, radius - scale);

      float maxHealth = Math.max(player.getMaxHealth(), 1.0F);
      float healthRatio = Math.max(0.0F, Math.min(player.getHealth() / maxHealth, 1.0F));
      healthAnimation.setTarget(healthRatio);
      float animatedHealth = healthAnimation.getValue();
      int healthPercent = Math.round(animatedHealth * 100.0F);
      String name = player.getGameProfile().name();
      float nameSize = 18.0F * scale;
      float percentSize = 15.0F * scale;
      float textY = renderY + padding + renderer.getTextHeight(vg, nameSize, Fonts.SEMIBOLD) / 2.0F;
      renderer.drawText(vg, name, x + padding, textY, -1, nameSize, Fonts.SEMIBOLD);
      String percentText = healthPercent + "%";
      float percentWidth = renderer.getTextWidth(vg, percentText, percentSize, Fonts.SEMIBOLD);
      renderer.drawText(vg, percentText, x + width - padding - percentWidth, textY,
         -1, percentSize, Fonts.SEMIBOLD);

      float barWidth = width - padding * 2.0F;
      float barHeight = 8.0F * scale;
      float barX = x + padding;
      float barY = renderY + height - padding - barHeight;
      renderer.drawRoundedRect(vg, barX, barY, barWidth, barHeight, 0xB412141C, barHeight / 2.0F);
      renderer.drawRoundedRect(vg, barX, barY, barWidth * animatedHealth, barHeight, 0xFF7094FF, barHeight / 2.0F);
      renderer.drawRoundedRect(vg, barX, barY, barWidth, barHeight / 2.0F, 0x19FFFFFF, barHeight / 2.0F);
   }
}
