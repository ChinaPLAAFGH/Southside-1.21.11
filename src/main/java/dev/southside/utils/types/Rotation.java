package dev.southside.utils.types;

import net.minecraft.world.phys.Vec3;

public final class Rotation {
   public float yaw;
   public float pitch;
   public Vec3 targetPosition;
   public Vec3 sourcePosition;

   public void fixedSensitivity(float sensitivity) {
      float adjusted = sensitivity * 0.6F + 0.2F;
      float step = adjusted * adjusted * adjusted * 1.2F;
      this.yaw -= this.yaw % step;
      this.pitch -= this.pitch % step;
   }

   public void setYaw(float yaw) {
      this.yaw = yaw;
   }

   public float getPitch() {
      return this.pitch;
   }

   public float getYaw() {
      return this.yaw;
   }

   public Rotation(float yaw, float pitch, Vec3 targetPosition, Vec3 sourcePosition) {
      this.yaw = yaw;
      this.pitch = pitch;
      this.targetPosition = targetPosition;
      this.sourcePosition = sourcePosition;
   }

   public Vec3 getSourcePosition() {
      return this.sourcePosition;
   }

   public void setTargetPosition(Vec3 targetPosition) {
      this.targetPosition = targetPosition;
   }

   public Rotation(float yaw, float pitch) {
      this.yaw = yaw;
      this.pitch = pitch;
   }

   public Vec3 getTargetPosition() {
      return this.targetPosition;
   }

   public void setPitch(float pitch) {
      this.pitch = pitch;
   }

   public void setSourcePosition(Vec3 sourcePosition) {
      this.sourcePosition = sourcePosition;
   }

}
