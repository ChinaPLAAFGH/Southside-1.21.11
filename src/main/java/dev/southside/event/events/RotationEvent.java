package dev.southside.event.events;


public class RotationEvent {
   private boolean disableRotation;

   public void setDisableRotation(boolean disableRotation) {
      this.disableRotation = disableRotation;
   }

   public RotationEvent(boolean disableRotation) {
      this.disableRotation = disableRotation;
   }

   public boolean isDisableRotation() {
      return this.disableRotation;
   }
}
