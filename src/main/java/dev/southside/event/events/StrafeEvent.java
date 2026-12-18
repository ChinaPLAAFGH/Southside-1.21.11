package dev.southside.event.events;


public class StrafeEvent {
   public float yaw;

   public float getYaw() {
      return this.yaw;
   }

   public void setYaw(float yaw) {
      this.yaw = yaw;
   }

   public StrafeEvent(float yaw) {
      this.yaw = yaw;
   }
}
