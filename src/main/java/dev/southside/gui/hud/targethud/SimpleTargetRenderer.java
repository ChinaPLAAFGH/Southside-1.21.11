package dev.southside.gui.hud.targethud;

import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.southside.gui.animation.AnimatedFloat;
import dev.southside.utils.render.Glass;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.player.AbstractClientPlayer;

public class SimpleTargetRenderer {
   private static final float WIDTH = 170.0F;
   private static final float HEIGHT = 44.0F;
   private static final float HEAD_SIZE = 32.0F;
   private static final int BACKGROUND_COLOR = 0xB4000000;
   private static final int TRACK_COLOR = 0x1EFFFFFF;
   private static final int FILL_COLOR = 0xDCFFFFFF;
   private static final int HEALTH_TEXT_COLOR = 0xFFB4B4B4;
   public final AnimatedFloat offsetAnimation = new AnimatedFloat(3.0F, 0.0F);
   public final AnimatedFloat healthAnimation = new AnimatedFloat(3.0F, 1.0F);
   public AbstractClientPlayer player;

   public SimpleTargetRenderer(AbstractClientPlayer player) {
      this.player = player;
   }

   public void drawHead(GuiGraphics context, float scale, float x, float y) {
      var matrices = context.pose();
      matrices.pushMatrix();
      matrices.translate(x, y + offsetAnimation.getValue());
      float headSize = HEAD_SIZE * scale;
      float inset = (HEIGHT * scale - headSize) / 2.0F;
      PlayerFaceRenderer.draw(context, player.getSkin(), (int) inset, (int) inset, (int) headSize);
      matrices.popMatrix();
   }

   public void render(long vg, float scale, float x, float y) {
      if (offsetAnimation.getValue() < -(HEIGHT * scale)) {
         return;
      }

      float renderY = offsetAnimation.getValue() + y;
      float width = WIDTH * scale;
      float height = HEIGHT * scale;
      float headSize = HEAD_SIZE * scale;
      float headTop = renderY + (height - headSize) / 2.0F;
      float headBottom = headTop + headSize;
      float contentX = x + 44.0F * scale;
      float contentWidth = width - 6.0F * scale - 44.0F * scale;
      NanoVGHelper renderer = NanoVGHelper.INSTANCE;
      Glass.panel(vg, x, renderY, width, height, 5.0F * scale, Glass.Style.DARK, 1.0F, 5.0F * scale);

      float barHeight = 3.0F * scale;
      float barY = headBottom - barHeight - scale;
      float nameSize = 10.0F * scale;
      float nameY = headTop + renderer.getTextHeight(vg, nameSize, Fonts.SEMIBOLD) / 2.0F;
      renderer.drawTextWithFormatting(vg, player.getGameProfile().name(), contentX, nameY,
         -1, nameSize, Fonts.SEMIBOLD);

      float healthRatio = player.getHealth() / player.getMaxHealth();
      healthAnimation.setTarget(healthRatio);
      String healthText = String.format("%.1f HP", player.getHealth());
      renderer.drawText(vg, healthText, contentX, headTop + headSize * 0.5F,
         HEALTH_TEXT_COLOR, 8.0F * scale, Fonts.REGULAR);
      renderer.drawRect(vg, contentX, barY, contentWidth, barHeight, TRACK_COLOR);
      float fillWidth = contentWidth * healthAnimation.getValue();
      if (fillWidth > 0.5F) {
         renderer.drawRect(vg, contentX, barY, fillWidth, barHeight, FILL_COLOR);
      }
   }
}
