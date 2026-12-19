package dev.southside.gui.hud.targethud;

import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Font;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.southside.gui.animation.AnimatedFloat;
import dev.southside.utils.render.Glass;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public class SouthsideTargetRenderer {
   private static final int HISTORY_SAMPLES = 20;
   private static final long HISTORY_MASK = (1L << HISTORY_SAMPLES) - 1L;
   public final AnimatedFloat offsetAnimation = new AnimatedFloat(3.0F, 0.0F);
   public final AnimatedFloat healthAnimation = new AnimatedFloat(3.0F, 1.0F);
   public AbstractClientPlayer player;
   private long blockHistory;

   public SouthsideTargetRenderer(AbstractClientPlayer player) {
      this.player = player;
   }

   private boolean isBlockingItem(ItemStack stack) {
      return stack != null && !stack.isEmpty()
         && (dev.southside.utils.ItemKinds.isSword(stack.getItem()) || stack.is(Items.SHIELD));
   }

   private void updateBlockHistory() {
      boolean blocking = player.isUsingItem() && isBlockingItem(player.getUseItem());
      blockHistory = (blockHistory << 1 | (blocking ? 1L : 0L)) & HISTORY_MASK;
   }

   private int getBlockRate() {
      return Math.min(100, Math.round((float) Long.bitCount(blockHistory) / HISTORY_SAMPLES * 100.0F));
   }

   public void drawHead(GuiGraphics context, float scale, float x, float y) {
      float offset = offsetAnimation.getValue();
      if (offset < -(50.0F * scale)) {
         return;
      }
      float renderY = y + offset;
      var matrices = context.pose();
      matrices.pushMatrix();
      matrices.translate(x + 5.0F * scale, renderY + 2.0F * scale);
      int headSize = Math.max(1, Math.round(24.0F * scale));
      PlayerFaceRenderer.draw(context, player.getSkin(), 0, 0, headSize);
      matrices.popMatrix();
   }

   public void render(long vg, float scale, float x, float y) {
      float offset = offsetAnimation.getValue();
      if (offset < -(50.0F * scale)) {
         return;
      }
      NanoVGHelper renderer = NanoVGHelper.INSTANCE;
      float renderY = y + offset;
      float width = 120.0F * scale;
      float mainHeight = 28.0F * scale;
      float gap = 2.0F * scale;
      float footerHeight = 12.0F * scale;
      float footerY = renderY + mainHeight + gap;
      updateBlockHistory();

      float radius = 3.0F * scale;
      Glass.panel(vg, x, renderY, width, mainHeight, radius, Glass.Style.DARK, 1.0F, 4.0F * scale);
      Glass.panel(vg, x, footerY, width, footerHeight, radius, Glass.Style.DARK, 1.0F, 0.0F);
      float padding = 6.0F * scale;
      float headX = x + 5.0F * scale;
      float contentX = headX + 24.0F * scale + padding;
      String name = player.getGameProfile().name();
      float nameSize = 9.0F * scale;
      float availableWidth = x + width - contentX - padding;
      name = truncateToWidth(renderer, vg, name, availableWidth, nameSize, Fonts.SEMIBOLD);
      float nameY = renderY + 4.0F * scale + 5.5F * scale;
      renderer.drawText(vg, name, contentX, nameY, -1, nameSize, Fonts.SEMIBOLD);

      float maxHealth = Math.max(player.getMaxHealth(), 1.0F);
      float healthRatio = player.getHealth() / maxHealth;
      healthAnimation.setTarget(healthRatio < 0.0F ? 0.0F : Math.min(healthRatio, 1.0F));
      float animatedHealth = healthAnimation.getValue();
      float barHeight = 2.5F * scale;
      float barY = renderY + 19.0F * scale;
      float barWidth = Math.max(1.0F, x + width - contentX - padding);
      renderer.drawRoundedRect(vg, contentX, barY, barWidth, barHeight, 0xC8282828, barHeight / 2.0F);
      if (animatedHealth > 0.02F) {
         renderer.drawRoundedRect(vg, contentX, barY, barWidth * animatedHealth, barHeight, -1, barHeight / 2.0F);
      }

      String details = String.format("Health: %.1f  Block Rate: %d%%", player.getHealth(), getBlockRate());
      float detailsSize = 8.0F * scale;
      float detailsY = footerY + (footerHeight - detailsSize) / 2.0F + 5.0F * scale;
      renderer.drawText(vg, details, x + padding, detailsY, 0xFFDCDCDC, detailsSize, Fonts.REGULAR);
   }

   private static String truncateToWidth(NanoVGHelper renderer, long vg, String text, float maxWidth, float fontSize, Font font) {
      if (text == null) {
         return "";
      }
      if (renderer.getTextWidth(vg, text, fontSize, font) <= maxWidth) {
         return text;
      }
      if (renderer.getTextWidth(vg, "...", fontSize, font) > maxWidth) {
         return "";
      }

      int low = 0;
      int high = text.length();
      while (low < high) {
         int middle = (low + high + 1) >>> 1;
         String candidate = text.substring(0, middle) + "...";
         if (renderer.getTextWidth(vg, candidate, fontSize, font) <= maxWidth) {
            low = middle;
         } else {
            high = middle - 1;
         }
      }
      return text.substring(0, low) + "...";
   }
}
