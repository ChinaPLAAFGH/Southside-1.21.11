package dev.southside.event.events;

import dev.southside.event.Event;

public class PlayerMoveEvent extends Event {
   public double x;
   public double y;
   public double z;

   public double getZ() {
      return this.z;
   }

   public PlayerMoveEvent(double x, double y, double z) {
      this.x = x;
      this.y = y;
      this.z = z;
   }

   public double getX() {
      return this.x;
   }

   public void setY(double y) {
      this.y = y;
   }

   public void setX(double x) {
      this.x = x;
   }

   public double getY() {
      return this.y;
   }

   public void setZ(double z) {
      this.z = z;
   }
}
