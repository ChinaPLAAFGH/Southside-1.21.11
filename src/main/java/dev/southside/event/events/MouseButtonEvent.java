package dev.southside.event.events;

public class MouseButtonEvent {
   public int button;
   public int action;
   public int modifiers;

   public MouseButtonEvent(int button, int action, int modifiers) {
      this.button = button;
      this.action = action;
      this.modifiers = modifiers;
   }

   public int getButton() {
      return button;
   }

   public int getAction() {
      return action;
   }

   public int getModifiers() {
      return modifiers;
   }
}
