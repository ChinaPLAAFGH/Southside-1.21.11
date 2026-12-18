package dev.southside.utils.math;

public class Vec3 {
   public double x;
   public double y;
   public double z;

   public double getX() {
      return this.x;
   }

   public Vec3 subtract(Vec3 other) {
      return this.add(-other.x, -other.y, -other.z);
   }

   public double getZ() {
      return this.z;
   }

   public Vec3 add(double deltaX, double deltaY, double deltaZ) {
      return new Vec3(this.x + deltaX, this.y + deltaY, this.z + deltaZ);
   }

   public double length() {
      return Math.sqrt(this.x * this.x + this.y * this.y + this.z * this.z);
   }

   public Vec3 scale(double factor) {
      return new Vec3(this.x * factor, this.y * factor, this.z * factor);
   }

   public Vec3 subtract(double deltaX, double deltaY, double deltaZ) {
      return this.add(-deltaX, -deltaY, -deltaZ);
   }

   @Override
   public boolean equals(Object candidate) {
      if (!(candidate instanceof Vec3 other)) {
         return false;
      } else {
         return Math.floor(this.x) == Math.floor(other.x) && Math.floor(this.y) == Math.floor(other.y) && Math.floor(this.z) == Math.floor(other.z);
      }
   }

   public Vec3 add(Vec3 other) {
      return this.add(other.x, other.y, other.z);
   }

   public void setX(double x) {
      this.x = x;
   }

   public double distanceTo(Vec3 other) {
      return Math.sqrt(Math.pow(other.x - this.x, 2.0) + Math.pow(other.y - this.y, 2.0) + Math.pow(other.z - this.z, 2.0));
   }

   public Vec3(double x, double y, double z) {
      this.x = x;
      this.y = y;
      this.z = z;
   }

   public double getY() {
      return this.y;
   }

   public void setY(double y) {
      this.y = y;
   }

   public void setZ(double z) {
      this.z = z;
   }
}
