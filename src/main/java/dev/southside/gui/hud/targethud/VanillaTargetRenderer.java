package dev.southside.gui.hud.targethud;

import cc.polyfrost.oneconfig.libs.universal.UResolution;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import cc.polyfrost.oneconfig.renderer.scissor.Scissor;
import cc.polyfrost.oneconfig.renderer.scissor.ScissorHelper;
import dev.southside.gui.animation.AnimatedFloat;
import dev.southside.module.impl.combat.KillAura;
import dev.southside.utils.render.Glass;
import dev.southside.render.nanovg.ContinuousCorners;
import dev.southside.utils.color.ColorUtil;
import java.awt.Color;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import org.lwjgl.nanovg.NVGColor;
import org.lwjgl.nanovg.NanoVG;

public class VanillaTargetRenderer {
   public static final float WIDTH = 197.5F;
   public static final float HEIGHT = 68.0F;
   private static final float HEADER_PADDING = 11.25F;
   private static final float CONTENT_LEFT = 58.0F;
   private static final float CONTENT_RIGHT = 12.0F;
   private static final int FULL_ARMOR = 20;
   private static final int METER_TRACK = 0x40FFFFFF;
   private static final int ARMOR_COLOR = 0xFF81AEFF;
   private static final int HEALTH_COLOR = 0xFFF47780;

   public final AnimatedFloat slideOffset = new AnimatedFloat(3.0F, 0.0F);
   private final AnimatedFloat armorAnim;
   private final AnimatedFloat healthAnim;
   public final AnimatedFloat highlightAnim = new AnimatedFloat(10.0F, 0.0F);
   public AbstractClientPlayer player;
   private final TargetSkinRenderer skinRenderer = new TargetSkinRenderer();

   public VanillaTargetRenderer(AbstractClientPlayer player) {
      this.player = player;
      armorAnim = new AnimatedFloat(3.0F, ratio(player.getArmorValue(), FULL_ARMOR));
      healthAnim = new AnimatedFloat(3.0F, ratio(player.getHealth(), player.getMaxHealth()));
   }

   public void drawPanel(long vg, float scale, float x, float y) {
      float offset = slideOffset.getValue();
      if (offset <= -HEIGHT * scale) {
         return;
      }
      float renderY = y + offset;
      NanoVGHelper renderer = NanoVGHelper.INSTANCE;
      ScissorHelper scissors = ScissorHelper.INSTANCE;
      float radius = 7.5F * scale;
      float width = WIDTH * scale;
      float height = HEIGHT * scale;
      Glass.panel(vg, x, renderY, width, height, radius, Glass.Style.DARK, 1.0F, 8.0F * scale);
      Scissor highlightClip = scissors.scissor(vg, x, renderY, 4.0F * scale, height);
      if (player == KillAura.target) {
         highlightAnim.setTarget(1.0F);
         highlightAnim.setValue(1.0F);
         renderer.drawRoundedRect(vg, x, renderY, width, height, -1, radius);
         scissors.resetScissor(vg, highlightClip);
         renderer.drawDropShadow(vg, x + 3.0F * scale, renderY, scale, height,
            8.5F, 0.01F, radius, new Color(255, 255, 255, 150));
      } else {
         highlightAnim.setTarget(0.0F);
         int alpha = (int) ColorUtil.lerpFloat(0.0F, 150.0F, highlightAnim.getValue());
         renderer.drawRoundedRect(vg, x, renderY, width, height, new Color(255, 255, 255, alpha).getRGB(), radius);
         scissors.resetScissor(vg, highlightClip);
         int shadowAlpha = (int) ColorUtil.lerpFloat(0.0F, 150.0F, highlightAnim.getValue());
         renderer.drawDropShadow(vg, x + 3.0F * scale, renderY, scale, height,
            8.5F, 0.01F, radius, new Color(255, 255, 255, shadowAlpha));
      }

      float contentX = x + CONTENT_LEFT * scale;
      float nameSize = 13.0F * scale;
      float lineHeight = renderer.getTextHeight(vg, nameSize, Fonts.SEMIBOLD);
      float nameY = renderY + HEADER_PADDING * scale + lineHeight / 2.0F;
      renderer.drawTextWithFormatting(vg, player.getGameProfile().name(), (int) contentX,
         nameY, -1, nameSize, Fonts.SEMIBOLD);

      int armor = player.getArmorValue();
      float health = player.getHealth();
      float maxHealth = player.getMaxHealth();
      armorAnim.setTarget(ratio(armor, FULL_ARMOR));
      healthAnim.setTarget(ratio(health, maxHealth));

      float widthForMeters = (WIDTH - CONTENT_LEFT - CONTENT_RIGHT) * scale;
      float armorY = nameY + lineHeight / 2.0F + 7.0F * scale;
      drawMeter(renderer, vg, contentX, armorY, widthForMeters, scale,
         "Armor", armor + " / " + FULL_ARMOR, armorAnim.getValue(), ARMOR_COLOR);
      drawMeter(renderer, vg, contentX, armorY + 16.0F * scale, widthForMeters, scale,
         "Health", roundHealth(health) + " / " + roundHealth(maxHealth), healthAnim.getValue(), HEALTH_COLOR);
   }

   private static float ratio(float value, float maximum) {
      return maximum > 0.0F ? Mth.clamp(value / maximum, 0.0F, 1.0F) : 0.0F;
   }

   private static float roundHealth(float value) {
      return Math.round(value * 10.0F) / 10.0F;
   }

   private static void drawMeter(NanoVGHelper renderer, long vg, float x, float textY, float width, float scale,
                                 String label, String value, float progress, int color) {
      float textSize = 8.5F * scale;
      renderer.drawText(vg, label, x, textY, 0xFFD6D8DF, textSize, Fonts.REGULAR);
      float valueWidth = renderer.getTextWidth(vg, value, textSize, Fonts.SEMIBOLD);
      renderer.drawText(vg, value, x + width - valueWidth, textY, color, textSize, Fonts.SEMIBOLD);

      float barY = textY + 5.5F * scale;
      float barHeight = 4.0F * scale;
      fillBar(renderer, vg, x, barY, width, barHeight, METER_TRACK);
      float filledWidth = width * progress;
      if (filledWidth > 0.0F) {
         fillBar(renderer, vg, x, barY, filledWidth, barHeight, color);
      }
   }

   private static void fillBar(NanoVGHelper renderer, long vg, float x, float y, float width, float height, int color) {
      NanoVG.nvgBeginPath(vg);
      ContinuousCorners.rect(vg, x, y, width, height, height * 0.5F);
      try (NVGColor fill = renderer.color(vg, color)) {
         NanoVG.nvgFill(vg);
      }
   }

   public void renderEntry(long vg, float scale, float x, float y) {
      float headSize = 30.0F * scale;
      float headX = x + 16.0F * scale;
      float headY = y + slideOffset.getValue() + HEADER_PADDING * scale;
      float radius = 6.0F * scale;
      skinRenderer.draw(vg, player, headX, headY, headSize, radius);
   }
}
