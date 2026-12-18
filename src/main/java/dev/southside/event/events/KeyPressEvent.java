package dev.southside.event.events;


public class KeyPressEvent {
   public int keyCode;

   public KeyPressEvent(int keyCode) {
      this.keyCode = keyCode;
   }

   public int getKeyCode() {
      return this.keyCode;
   }
}
