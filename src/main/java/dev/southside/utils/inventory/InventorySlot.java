package dev.southside.utils.inventory;

import dev.southside.utils.MinecraftInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

public record InventorySlot(int slotIndex, int count) {
   @Override
   public int hashCode() {
      return this.slotIndex;
   }

   public boolean isHotbar() {
      return this.slotIndex >= 0 && this.slotIndex <= 8;
   }

   public boolean isValid() {
      return this.slotIndex != -1;
   }

   public boolean isMainHand() {
      return this.getHand() == InteractionHand.MAIN_HAND;
   }

   @Override
   public boolean equals(Object obj) {
      return obj instanceof InventorySlot other && this.slotIndex == other.slotIndex;
   }

   public ItemStack getStack() {
      return MinecraftInstance.client.player.getInventory().getItem(this.slotIndex);
   }

   public boolean isArmorSlot() {
      return this.slotIndex >= 36 && this.slotIndex <= 39;
   }

   public boolean isMainInventory() {
      return this.slotIndex >= 9 && this.slotIndex <= 35;
   }

   public boolean isOffHand() {
      return this.getHand() == InteractionHand.OFF_HAND;
   }

   public InteractionHand getHand() {
      // Matches Meteor Client v0.5.8 FindItemResult: the selected inventory slot is the main hand.
      if (this.slotIndex == 45) {
         return InteractionHand.OFF_HAND;
      }
      if (MinecraftInstance.client.player != null
         && this.slotIndex == MinecraftInstance.client.player.getInventory().getSelectedSlot()) {
         return InteractionHand.MAIN_HAND;
      }
      return null;
   }
}
