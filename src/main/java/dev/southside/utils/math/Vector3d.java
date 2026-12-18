package dev.southside.utils.math;

public class Vector3d {
   public final double x;
   public final double y;
   public final double z;

   public Vector3d multiply(double factor) {
      return new Vector3d(this.x * factor, this.y * factor, this.z * factor);
   }

   public double getX() {
      return this.x;
   }

   public Vector3d(double x, double y, double z) {
      this.x = x;
      this.y = y;
      this.z = z;
   }

   public double getZ() {
      return this.z;
   }

   public double getY() {
      return this.y;
   }

   @Override
   public boolean equals(Object candidate) {
      if (!(candidate instanceof Vector3d other)) {
         return false;
      } else {
         return Math.floor(this.x) == Math.floor(other.x) && Math.floor(this.y) == Math.floor(other.y) && Math.floor(this.z) == Math.floor(other.z);
      }
   }

   public double length() {
      return Math.sqrt(this.x * this.x + this.y * this.y + this.z * this.z);
   }

   public Vector3d add(double deltaX, double deltaY, double deltaZ) {
      return new Vector3d(this.x + deltaX, this.y + deltaY, this.z + deltaZ);
   }

   public Vector3d add(Vector3d other) {
      return this.add(other.x, other.y, other.z);
   }

   public Vector3d subtract(Vector3d other) {
      return this.add(-other.x, -other.y, -other.z);
   }

   public Vector3d subtract(double deltaX, double deltaY, double deltaZ) {
      return this.add(-deltaX, -deltaY, -deltaZ);
   }
}
