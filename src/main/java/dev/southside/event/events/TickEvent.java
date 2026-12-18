package dev.southside.event.events;

import dev.southside.event.Stage;

public class TickEvent {
   public Stage state;

   public void setState(Stage state) {
      this.state = state;
   }

   public TickEvent(Stage state) {
      this.state = state;
   }

   public Stage getState() {
      return this.state;
   }
}
