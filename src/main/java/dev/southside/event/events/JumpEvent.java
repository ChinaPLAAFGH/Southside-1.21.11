package dev.southside.event.events;


public class JumpEvent {
   public float yaw;

   public JumpEvent(float yaw) {
      this.yaw = yaw;
   }

   public void setYaw(float yaw) {
      this.yaw = yaw;
   }

   public float getYaw() {
      return this.yaw;
   }
}
