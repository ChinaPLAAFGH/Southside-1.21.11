package dev.southside.event.events;


public class KeyInputEvent {
   public int keyCode;
   public int scancode;
   public int action;
   public int modifiers;

   public int getKeyCode() {
      return this.keyCode;
   }

   public KeyInputEvent(int keyCode, int scancode, int action, int modifiers) {
      this.keyCode = keyCode;
      this.scancode = scancode;
      this.action = action;
      this.modifiers = modifiers;
   }

   public int getAction() {
      return this.action;
   }

   public int getModifiers() {
      return this.modifiers;
   }

   public int getScancode() {
      return this.scancode;
   }
}
