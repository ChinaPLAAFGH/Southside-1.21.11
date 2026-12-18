package dev.southside.gui.hud;

import cc.polyfrost.oneconfig.config.options.impl.Slider;
import cc.polyfrost.oneconfig.config.options.impl.Switch;
import cc.polyfrost.oneconfig.hud.Hud;
import cc.polyfrost.oneconfig.libs.universal.UMatrixStack;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.southside.module.impl.render.InventoryHUD;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

public class InventoryHudElement extends Hud {
   private static final int SLOT_SIZE = 16;
   private static final int SLOT_SPACING = 18;
   private static final int PADDING = 4;
   private static final int TITLE_HEIGHT = 12;
   private static final int COLUMNS = 9;
   private static final int ROWS = 3;
   private static final int PANEL_WIDTH = 168;
   private static final int GRID_HEIGHT = 60;

   public final Switch background = new Switch("Background", true);
   public final Slider backgroundAlpha = new Slider("Background Alpha", 120, 0, 255, 1);
   public final Switch showTitle = new Switch("Show Title", true);
   public final Switch bindToTab = new Switch("Bind to Tab", false);

   @Override
   public void draw(GuiGraphics context, UMatrixStack matrixStack, float x, float y, float scale, boolean preview) {
      if (client.player == null) {
         return;
      }

      if (!preview && bindToTab != null && bindToTab.getValue()) {
         if (!client.options.keyPlayerList.isDown()) {
            return;
         }

         int scaledPanelWidth = (int)(PANEL_WIDTH * scale);
         x = (float)(client.getWindow().getGuiScaledWidth() - scaledPanelWidth) / 2.0F;
         y = (float)client.getWindow().getGuiScaledHeight() / 2.0F + 10.0F;
      }

      drawInventoryGrid(context, x, y, scale);
   }

   @Override
   public float getWidth(float scale, boolean preview) {
      return PANEL_WIDTH * scale;
   }

   @Override
   public float getHeight(float scale, boolean preview) {
      int titleHeight = !InventoryHUD.modeSetting.isMode("Simple") && isTitleVisible() ? TITLE_HEIGHT : 0;
      return (GRID_HEIGHT + titleHeight) * scale;
   }

   private boolean isTitleVisible() {
      return showTitle != null && showTitle.getValue();
   }

   private void drawInventoryGrid(GuiGraphics context, float x, float y, float scale) {
      Inventory inventory = client.player.getInventory();
      boolean simple = InventoryHUD.modeSetting.isMode("Simple");
      int titleHeight = !simple && isTitleVisible() ? TITLE_HEIGHT : 0;
      int panelHeight = GRID_HEIGHT + titleHeight;

      var matrices = context.pose();
      matrices.pushMatrix();
      matrices.translate(x, y);
      matrices.scale(scale, scale);

      if (simple) {
         context.fill(0, 0, PANEL_WIDTH, panelHeight, 0xB4000000);
      } else {
         drawPanel(context, panelHeight);
      }

      for (int row = 0; row < ROWS; row++) {
         for (int column = 0; column < COLUMNS; column++) {
            int inventorySlot = COLUMNS + row * COLUMNS + column;
            ItemStack stack = inventory.getItem(inventorySlot);
            int slotX = PADDING + column * SLOT_SPACING;
            int slotY = PADDING + titleHeight + row * SLOT_SPACING;
            context.fill(slotX, slotY, slotX + SLOT_SIZE, slotY + SLOT_SIZE, 0x40000000);
            if (!stack.isEmpty()) {
               context.renderItem(stack, slotX, slotY);
               context.renderItemDecorations(client.font, stack, slotX, slotY);
            }
         }
      }

      matrices.popMatrix();
   }

   private void drawPanel(GuiGraphics context, int height) {
      if (background != null && background.getValue()) {
         int alpha = backgroundAlpha != null ? backgroundAlpha.getValue().intValue() : 120;
         context.fill(0, 0, PANEL_WIDTH, height, alpha << 24 | 0x141414);
         if (isTitleVisible()) {
            int titleAlpha = Math.min(alpha + 30, 255);
            context.fill(0, 0, PANEL_WIDTH, TITLE_HEIGHT, titleAlpha << 24 | 0x1E1E1E);
         }
      }

      if (isTitleVisible()) {
         context.drawString(client.font, "Inventory", PADDING, 2, -1, false);
      }
   }
}
