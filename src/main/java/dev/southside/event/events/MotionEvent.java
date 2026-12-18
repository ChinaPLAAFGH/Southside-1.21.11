package dev.southside.event.events;

import dev.southside.event.Event;
import dev.southside.event.Stage;

public class MotionEvent extends Event {
   public double x;
   public double y;
   public double z;
   public float yaw;
   public float pitch;
   public boolean onGround;
   public boolean horizontalCollision;
   public boolean rotationModified = false;
   public Stage phase;
   public boolean forceGroundPacket;
   private boolean forceFullPacket;

   public boolean isForceFullPacket() {
      return this.forceFullPacket;
   }

   public void setForceFullPacket(boolean forceFullPacket) {
      this.forceFullPacket = forceFullPacket;
   }

   public boolean isForceGroundPacket() {
      return this.forceGroundPacket;
   }

   public void setY(double y) {
      this.y = y;
   }

   public void setForceGroundPacket(boolean forceGroundPacket) {
      this.forceGroundPacket = forceGroundPacket;
   }

   public void setPhase(Stage phase) {
      this.phase = phase;
   }

   public Stage getPhase() {
      return this.phase;
   }

   public void setYaw(float yaw) {
      this.yaw = yaw;
      this.rotationModified = true;
   }

   public float getYaw() {
      return this.yaw;
   }

   public MotionEvent(double x, double y, double z, float yaw, float pitch, boolean onGround, boolean horizontalCollision, Stage phase) {
      this.x = x;
      this.y = y;
      this.z = z;
      this.yaw = yaw;
      this.pitch = pitch;
      this.onGround = onGround;
      this.horizontalCollision = horizontalCollision;
      this.phase = phase;
      this.forceGroundPacket = false;
   }

   public float getPitch() {
      return this.pitch;
   }

   public void setZ(double z) {
      this.z = z;
   }

   public double getZ() {
      return this.z;
   }

   public void setOnGround(boolean onGround) {
      this.onGround = onGround;
   }

   public boolean isRotationModified() {
      return this.rotationModified;
   }

   public void setPitch(float pitch) {
      this.pitch = pitch;
   }

   public boolean isOnGround() {
      return this.onGround;
   }

   public void setHorizontalCollision(boolean horizontalCollision) {
      this.horizontalCollision = horizontalCollision;
   }

   public void setRotationModified(boolean rotationModified) {
      this.rotationModified = rotationModified;
   }

   public double getX() {
      return this.x;
   }

   public boolean isHorizontalCollision() {
      return this.horizontalCollision;
   }

   public void setX(double x) {
      this.x = x;
   }

   public double getY() {
      return this.y;
   }
}
