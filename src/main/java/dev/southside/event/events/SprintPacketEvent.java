package dev.southside.event.events;

import dev.southside.event.Event;

public class SprintPacketEvent extends Event {
   public boolean sprinting;

   public void setSprinting(boolean sprinting) {
      this.sprinting = sprinting;
   }

   public boolean isSprinting() {
      return this.sprinting;
   }

   public SprintPacketEvent(boolean sprinting) {
      this.sprinting = sprinting;
   }
}
