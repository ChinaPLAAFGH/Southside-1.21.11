package dev.southside.gui.hud;

import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import dev.southside.utils.render.Glass;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public final class HotbarRenderer {
   @FunctionalInterface
   public interface SlotRenderer {
      void draw(int x, int y, ItemStack stack, int seed);
   }

   private final HotbarSelection selection = new HotbarSelection();
   private final Identifier attackBackground;
   private final Identifier attackProgress;

   public HotbarRenderer(Identifier attackBackground, Identifier attackProgress) {
      this.attackBackground = attackBackground;
      this.attackProgress = attackProgress;
   }

   public void render(GuiGraphics drawContext, Player player, boolean animateSelection, boolean showAttackIndicator, SlotRenderer slots) {
      int centerX = drawContext.guiWidth() / 2;
      int leftX = centerX - 99;
      int hotbarY = drawContext.guiHeight() - 25;
      int slotOffset = player.getInventory().getSelectedSlot() * 22;
      float outlineX = leftX + selection.offset(slotOffset, animateSelection, System.nanoTime());
      NanoVGHelper renderer = NanoVGHelper.INSTANCE;
      renderer.setupAndDraw(true, vg -> {
         Glass.panel(vg, leftX - 1, hotbarY - 1, 200.0F, 24.0F, 6.0F, Glass.Style.DARK, 1.0F, 6.0F);
         renderer.drawHollowRoundRect(vg, outlineX, hotbarY, 22.0F, 22.0F, 0xFFFFFFFF, 4.0F, 0.6F);
      });

      for (int slot = 0; slot < 9; slot++) {
         int itemX = leftX + slot * 22 + 3;
         ItemStack stack = player.getInventory().getNonEquipmentItems().get(slot);
         slots.draw(itemX, hotbarY + 3, stack, slot + 1);
      }

      ItemStack offHandStack = player.getOffhandItem();
      if (!offHandStack.isEmpty()) {
         HumanoidArm offHandArm = player.getMainArm().getOpposite();
         int offHandX = offHandArm == HumanoidArm.LEFT ? leftX - 24 : centerX + 99 + 4;
         slots.draw(offHandX, hotbarY + 3, offHandStack, 10);
      }

      if (showAttackIndicator) drawAttackIndicator(drawContext, player, leftX, centerX, hotbarY);
   }

   private void drawAttackIndicator(GuiGraphics drawContext, Player player, int leftX, int centerX, int hotbarY) {
      float cooldownProgress = player.getAttackStrengthScale(0.0F);
      if (cooldownProgress >= 1.0F) return;

      int indicatorY = hotbarY + 2;
      int indicatorX = player.getMainArm() == HumanoidArm.LEFT ? leftX - 22 : centerX + 99 + 6;
      int filledHeight = (int)(cooldownProgress * 19.0F);
      drawContext.blitSprite(RenderPipelines.GUI_TEXTURED, attackBackground, indicatorX, indicatorY, 18, 18);
      drawContext.blitSprite(RenderPipelines.GUI_TEXTURED, attackProgress,
         18, 18, 0, 18 - filledHeight, indicatorX, indicatorY + 18 - filledHeight, 18, filledHeight);
   }
}
