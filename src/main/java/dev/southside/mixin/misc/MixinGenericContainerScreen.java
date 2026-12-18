package dev.southside.mixin.misc;

import dev.southside.Southside;
import dev.southside.module.impl.player.Stealer;
import dev.southside.utils.render.WorldToScreen;
import dev.southside.world.ChestTracker;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({ContainerScreen.class})
public abstract class MixinGenericContainerScreen
   extends AbstractContainerScreen<ChestMenu>
   implements MenuAccess<ChestMenu> {
   @Unique
   private void renderContainerOverlay(GuiGraphics drawContext) {
      if (this.menu == null || Southside.INSTANCE.getModuleManager() == null) {
         return;
      }
      ChestTracker chestTracker = Southside.INSTANCE.getChestTracker();
      BlockPos chestPosition = chestTracker.getFrontChestPos();
      if (chestPosition == null) {
         return;
      }
      Vec3 center = chestPosition.getCenter();
      Vec2 screenPosition = WorldToScreen.getBoxScreenCenter(center.x, center.y, center.z, 0.0, 0.0);
      if (screenPosition == null) {
         return;
      }

      int x = (int)screenPosition.x;
      int y = (int)screenPosition.y;
      int height = (this.menu.slots.size() / 9 + 1) * 18 + 10;
      drawContext.fill(x, y, x + 172, y + height, 0x80000000);
      drawContext.drawString(this.font, "Container Contents", x + 5, y + 5, 0xFFFFFF);
      int dividerY = y + 20 + this.menu.getRowCount() * 18;
      drawContext.fill(x + 5, dividerY, x + 5 + 162, dividerY + 1, 0xFFFFFFFF);

      for (int slotIndex = 0; slotIndex < this.menu.slots.size(); slotIndex++) {
         Slot slot = this.menu.slots.get(slotIndex);
         ItemStack stack = slot.getItem();
         if (!stack.isEmpty()) {
            int row = slotIndex / 9;
            int column = slotIndex % 9;
            int itemX = x + 5 + column * 18;
            int itemY = y + 20 + row * 18;
            drawContext.renderItem(stack, itemX, itemY);
            drawContext.renderItemDecorations(this.font, stack, itemX, itemY);
         }
      }
   }

   protected MixinGenericContainerScreen(ChestMenu handler, Inventory inventory, Component title) {
      super(handler, inventory, title);
   }

   @Inject(
      method = {"Lnet/minecraft/client/gui/screens/inventory/ContainerScreen;render(Lnet/minecraft/client/gui/GuiGraphics;IIF)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void onRenderHead(GuiGraphics drawContext, int mouseX, int mouseY, float delta, CallbackInfo callbackInfo) {
      Stealer stealer = Southside.INSTANCE.getModuleManager().getModuleByClass(Stealer.class);
      if (stealer.isEnabled() && stealer.silentlyStealing.getValue()) {
         callbackInfo.cancel();
         this.renderContainerOverlay(drawContext);
      }
   }
}
