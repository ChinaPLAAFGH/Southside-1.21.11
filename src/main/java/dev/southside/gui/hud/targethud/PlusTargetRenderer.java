package dev.southside.gui.hud.targethud;

import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.southside.gui.animation.AnimatedFloat;
import dev.southside.module.impl.client.Theme;
import java.awt.Color;
import java.math.BigDecimal;
import java.math.RoundingMode;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.player.AbstractClientPlayer;

public class PlusTargetRenderer {
   public final AnimatedFloat offsetAnimation = new AnimatedFloat(3.0F, 0.0F);
   public final AnimatedFloat healthAnimation = new AnimatedFloat(3.0F, 1.0F);
   public AbstractClientPlayer player;

   public PlusTargetRenderer(AbstractClientPlayer player) {
      this.player = player;
   }

   public void drawHead(GuiGraphics context, float scale, float x, float y) {
      var matrices = context.pose();
      matrices.pushMatrix();
      matrices.translate(x, y + offsetAnimation.getValue());
      float headSize = 32.0F * scale;
      float padding = 8.0F * scale;
      float headY = (40.0F * scale - headSize) / 2.0F;
      PlayerFaceRenderer.draw(context, player.getSkin(), (int)padding, (int)headY, (int)headSize);
      matrices.popMatrix();
   }

   public void render(long vg, float scale, float x, float y) {
      if (offsetAnimation.getValue() < -(40.0F * scale)) {
         return;
      }

      float top = offsetAnimation.getValue() + y;
      NanoVGHelper renderer = NanoVGHelper.INSTANCE;
      float fontSize = 20.0F * scale;
      float padding = 6.0F * scale;
      double health = player.getHealth();
      String name = player.getGameProfile().name();
      double roundedHealth = new BigDecimal(health).setScale(1, RoundingMode.HALF_UP).doubleValue();
      String text = name + " " + roundedHealth + " HP";
      float textWidth = renderer.getTextWidth(vg, text, fontSize, Fonts.SEMIBOLD);
      float lineHeight = renderer.getTextHeight(vg, fontSize, Fonts.SEMIBOLD);
      float width = padding * 2.0F + textWidth + 40.0F * scale;
      float height = 40.0F * scale;
      renderer.drawRoundedRect(vg, x, top, width, height, new Color(0, 0, 0, 100).getRGB(), 8.0F * scale);
      renderer.drawDropShadow(vg, x, top, width, height, 10.0F, 0.01F, 8.0F * scale, new Color(0, 0, 0, 80));
      float textX = x + padding + 40.0F * scale;
      float textY = top + padding + lineHeight / 2.0F;
      renderer.drawText(vg, text, textX, textY, Theme.getColor(0).getRGB(), fontSize, Fonts.SEMIBOLD);
      float barX = x + padding + 40.0F * scale;
      float barY = top + height - padding - 6.0F * scale;
      float barHeight = 6.0F * scale;
      renderer.drawRoundedRect(vg, barX, barY, textWidth, barHeight, new Color(0, 0, 0, 80).getRGB(), 3.0F * scale);
      float healthRatio = player.getHealth() / player.getMaxHealth();
      healthAnimation.setTarget(healthRatio);
      float filledWidth = textWidth * healthAnimation.getValue();
      int healthColor = Color.HSBtoRGB(Math.max(0.0F, healthRatio) / 3.0F, 1.0F, 1.0F);
      renderer.drawRoundedRect(vg, barX, barY, filledWidth, barHeight, healthColor, 3.0F * scale);
   }
}
