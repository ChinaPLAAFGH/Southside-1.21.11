package dev.southside.gui.hud.targethud;

import cc.polyfrost.oneconfig.libs.universal.UResolution;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import cc.polyfrost.oneconfig.renderer.scissor.Scissor;
import cc.polyfrost.oneconfig.renderer.scissor.ScissorHelper;
import dev.southside.gui.animation.AnimatedFloat;
import dev.southside.module.impl.combat.KillAura;
import dev.southside.utils.color.ColorUtil;
import dev.southside.utils.render.Glass;
import java.awt.Color;
import net.minecraft.client.player.AbstractClientPlayer;

public class RetroTargetRenderer {
   public final AnimatedFloat offsetAnimation = new AnimatedFloat(3.0F, 0.0F);
   public final AnimatedFloat healthAnimation = new AnimatedFloat(3.0F, 1.0F);
   public final AnimatedFloat highlightAnimation = new AnimatedFloat(10.0F, 0.0F);
   public AbstractClientPlayer player;
   private final TargetSkinRenderer skinRenderer = new TargetSkinRenderer();

   public RetroTargetRenderer(AbstractClientPlayer player) {
      this.player = player;
   }

   public void render(long vg, float scale, float x, float y) {
      if (offsetAnimation.getValue() < -30.0F * scale) {
         return;
      }
      float renderY = offsetAnimation.getValue() + y;
      String healthText = String.format("Health: %.1f /  %.1f", player.getHealth(), player.getMaxHealth());
      NanoVGHelper renderer = NanoVGHelper.INSTANCE;
      ScissorHelper scissors = ScissorHelper.INSTANCE;
      float width = Math.max(
         Math.max(renderer.getTextWidth(vg, healthText, 14.0F * scale, Fonts.REGULAR) + 80.0F * scale,
            renderer.getTextWidth(vg, player.getGameProfile().name(), 18.0F * scale, Fonts.SEMIBOLD) + 80.0F * scale),
         197.5F * scale);
      float filledWidth = width * healthAnimation.getValue();
      float lineHeight = renderer.getTextHeight(vg, 13.0F * scale, Fonts.SEMIBOLD);
      float textOffset = (62.5F * scale - 30.0F * scale) / 2.0F + lineHeight / 2.0F;
      boolean currentTarget = player == KillAura.target;
      highlightAnimation.setTarget(currentTarget ? 1.0F : 0.0F);
      if (currentTarget) {
         highlightAnimation.setValue(1.0F);
      }

      Scissor remainingClip = scissors.scissor(vg, x + filledWidth, renderY, width - filledWidth, 62.5F * scale);
      drawPanelLayer(vg, renderer, x, renderY, scale, width, textOffset, lineHeight, healthText, 0xBF222326, -1);
      scissors.resetScissor(vg, remainingClip);

      Scissor filledClip = scissors.scissor(vg, x, renderY, filledWidth, 62.5F * scale);
      int fillColor = currentTarget ? 0xC8FFFFFF
         : new Color(255, 255, 255, (int) ColorUtil.lerpFloat(140.0F, 200.0F, highlightAnimation.getValue())).getRGB();
      drawPanelLayer(vg, renderer, x, renderY, scale, width, textOffset, lineHeight, healthText, fillColor, 0xFF000000);
      scissors.resetScissor(vg, filledClip);
      healthAnimation.setTarget(player.getHealth() / player.getMaxHealth());
   }

   private void drawPanelLayer(long vg, NanoVGHelper renderer, float x, float y, float scale, float width,
                               float textOffset, float lineHeight, String healthText, int backgroundColor, int textColor) {
      Glass.Style style = (backgroundColor >>> 24) > 0x80 ? Glass.Style.LIGHT : Glass.Style.DARK;
      Glass.panel(vg, x, y, width, 62.5F * scale, 9.0F * scale, style, 1.0F, 0.0F);
      renderer.drawTextWithFormatting(vg, player.getGameProfile().name(), (int) (x + 60.0F * scale),
         y + textOffset, textColor, 18.0F * scale, Fonts.SEMIBOLD);
      renderer.drawTextWithFormatting(vg, healthText, x + 60.0F * scale,
         y + textOffset + lineHeight + 7.5F * scale, textColor, 14.0F * scale, Fonts.REGULAR);
   }

   public void renderHead(long vg, float scale, float x, float y) {
      float headSize = 40.0F * scale;
      float headX = x + 12.0F * scale;
      float headY = y + offsetAnimation.getValue() + (61.25F * scale - headSize) / 2.0F;
      float radius = 3.0F * scale;
      ScissorHelper scissors = ScissorHelper.INSTANCE;
      Scissor clip = scissors.scissor(vg, x - 5.0F * scale, y + 1.0F, UResolution.getScaledWidth(), UResolution.getScaledHeight());
      try {
         skinRenderer.draw(vg, player, headX, headY, headSize, radius);
      } finally {
         scissors.resetScissor(vg, clip);
      }
   }
}
