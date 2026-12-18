package dev.southside.event.events;

import dev.southside.event.Event;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

public class InteractItemEvent extends Event {
   public InteractionHand hand;
   public ItemStack itemStack;

   public ItemStack getItemStack() {
      return this.itemStack;
   }

   public InteractionHand getHand() {
      return this.hand;
   }

   public InteractItemEvent(InteractionHand hand, ItemStack itemStack) {
      this.hand = hand;
      this.itemStack = itemStack;
   }
}
