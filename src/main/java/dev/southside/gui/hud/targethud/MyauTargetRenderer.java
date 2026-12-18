package dev.southside.gui.hud.targethud;

import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.southside.gui.animation.AnimatedFloat;
import java.awt.Color;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.player.AbstractClientPlayer;

public class MyauTargetRenderer {
   private static final float WIDTH = 160.0F;
   private static final float HEIGHT = 40.0F;
   public final AnimatedFloat offsetAnimation = new AnimatedFloat(3.0F, 0.0F);
   public final AnimatedFloat healthAnimation = new AnimatedFloat(3.0F, 1.0F);
   public AbstractClientPlayer player;

   public MyauTargetRenderer(AbstractClientPlayer player) {
      this.player = player;
   }

   public void render(long vg, float scale, float x, float y) {
      if (offsetAnimation.getValue() < -(HEIGHT * scale)) {
         return;
      }

      float renderY = offsetAnimation.getValue() + y;
      float width = WIDTH * scale;
      float height = HEIGHT * scale;
      float border = scale;
      NanoVGHelper renderer = NanoVGHelper.INSTANCE;
      renderer.drawRect(vg, x, renderY, width, height, 0x32FFFFFF);
      renderer.drawRect(vg, x + border, renderY + border, width - border * 2.0F,
         height - border * 2.0F, 0x64141414);
      renderer.drawTextWithFormatting(vg, player.getGameProfile().name(), x + 44.0F * scale,
         renderY + 11.0F * scale, -1, 10.0F * scale, Fonts.REGULAR);

      float barX = x + 44.0F * scale;
      float barY = renderY + 25.0F * scale;
      float barWidth = width - 54.0F * scale;
      float barHeight = 6.0F * scale;
      renderer.drawRect(vg, barX, barY, barWidth, barHeight, 0x50000000);
      float healthRatio = player.getHealth() / player.getMaxHealth();
      healthAnimation.setTarget(healthRatio);
      float fillWidth = barWidth * healthAnimation.getValue();
      int healthColor = Color.HSBtoRGB(Math.max(0.0F, healthRatio) / 3.0F, 1.0F, 1.0F);
      renderer.drawRect(vg, barX, barY, fillWidth, barHeight, healthColor);
   }

   public void drawHead(GuiGraphics context, float scale, float x, float y) {
      var matrices = context.pose();
      matrices.pushMatrix();
      matrices.translate(x, y + offsetAnimation.getValue());
      float headSize = 28.0F * scale;
      float headX = 8.0F * scale;
      float headY = (HEIGHT * scale - headSize) / 2.0F;
      PlayerFaceRenderer.draw(context, player.getSkin(), (int) headX, (int) headY, (int) headSize);
      matrices.popMatrix();
   }
}
