package dev.southside.event.events;

import dev.southside.event.Event;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

public class UpdateHeldItemEvent extends Event {
   public InteractionHand hand;
   public ItemStack itemStack;

   public UpdateHeldItemEvent(InteractionHand hand, ItemStack itemStack) {
      this.hand = hand;
      this.itemStack = itemStack;
   }

   public void setItemStack(ItemStack itemStack) {
      this.itemStack = itemStack;
   }

   public void setItem(ItemStack item) {
      this.itemStack = item;
   }

   public InteractionHand getHand() {
      return this.hand;
   }

   public ItemStack getItemStack() {
      return this.itemStack;
   }
}
