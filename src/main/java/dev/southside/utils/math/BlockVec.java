package dev.southside.utils.math;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

public class BlockVec {
   public double x;
   public double y;
   public double z;

   public BlockVec subtractFrom(BlockVec other) {
      return new BlockVec(other.x - this.x, other.y - this.y, other.z - this.z);
   }

   public double distanceSquared(BlockVec other) {
      double deltaX = other.x - this.x;
      double deltaY = other.y - this.y;
      double deltaZ = other.z - this.z;
      return deltaX * deltaX + deltaY * deltaY + deltaZ * deltaZ;
   }

   public BlockVec(double x, double y, double z) {
      if (x == -0.0) {
         x = 0.0;
      }

      if (y == -0.0) {
         y = 0.0;
      }

      if (z == -0.0) {
         z = 0.0;
      }

      this.x = x;
      this.y = y;
      this.z = z;
   }

   public BlockVec add(double deltaX, double deltaY, double deltaZ) {
      return new BlockVec(this.x + deltaX, this.y + deltaY, this.z + deltaZ);
   }

   public double dot(BlockVec other) {
      return this.x * other.x + this.y * other.y + this.z * other.z;
   }

   public BlockVec intersectYPlane(BlockVec segmentEnd, double planeY) {
      double deltaX = segmentEnd.x - this.x;
      double deltaY = segmentEnd.y - this.y;
      double deltaZ = segmentEnd.z - this.z;
      if (deltaY * deltaY < 1.0E-7F) {
         return null;
      } else {
         double segmentFraction = (planeY - this.y) / deltaY;
         return segmentFraction >= 0.0 && segmentFraction <= 1.0 ? new BlockVec(this.x + deltaX * segmentFraction, this.y + deltaY * segmentFraction, this.z + deltaZ * segmentFraction) : null;
      }
   }

   public double length() {
      return (double)((float)Math.sqrt(this.x * this.x + this.y * this.y + this.z * this.z));
   }

   public BlockVec intersectZPlane(BlockVec segmentEnd, double planeZ) {
      double deltaX = segmentEnd.x - this.x;
      double deltaY = segmentEnd.y - this.y;
      double deltaZ = segmentEnd.z - this.z;
      if (deltaZ * deltaZ < 1.0E-7F) {
         return null;
      } else {
         double segmentFraction = (planeZ - this.z) / deltaZ;
         return segmentFraction >= 0.0 && segmentFraction <= 1.0 ? new BlockVec(this.x + deltaX * segmentFraction, this.y + deltaY * segmentFraction, this.z + deltaZ * segmentFraction) : null;
      }
   }

   public void set(Vec3 vector) {
      this.x = vector.x();
      this.y = vector.y();
      this.z = vector.z();
   }

   public BlockVec add(BlockVec other) {
      return this.add(other.x, other.y, other.z);
   }

   public BlockVec multiply(double xFactor, double yFactor, double zFactor) {
      return new BlockVec(this.x * xFactor, this.y * yFactor, this.z * zFactor);
   }

   @Override
   public String toString() {
      double z = this.z;
      double y = this.y;
      double x = this.x;
      return "(" + x + ", " + y + ", " + z + ")";
   }

   public BlockVec subtract(double deltaX, double deltaY, double deltaZ) {
      return this.add(-deltaX, -deltaY, -deltaZ);
   }

   public BlockVec intersectXPlane(BlockVec segmentEnd, double planeX) {
      double deltaX = segmentEnd.x - this.x;
      double deltaY = segmentEnd.y - this.y;
      double deltaZ = segmentEnd.z - this.z;
      if (deltaX * deltaX < 1.0E-7F) {
         return null;
      } else {
         double segmentFraction = (planeX - this.x) / deltaX;
         return segmentFraction >= 0.0 && segmentFraction <= 1.0 ? new BlockVec(this.x + deltaX * segmentFraction, this.y + deltaY * segmentFraction, this.z + deltaZ * segmentFraction) : null;
      }
   }

   public BlockVec cross(BlockVec other) {
      return new BlockVec(this.y * other.z - this.z * other.y, this.z * other.x - this.x * other.z, this.x * other.y - this.y * other.x);
   }

   public static BlockVec fromBlockPos(BlockPos position) {
      return new BlockVec((double)position.getX(), (double)position.getY(), (double)position.getZ());
   }

   public BlockVec flattenY() {
      return new BlockVec(this.x, 0.0, this.z);
   }

   public BlockVec subtract(BlockVec other) {
      return this.subtract(other.x, other.y, other.z);
   }

   public BlockVec scale(double factor) {
      return this.multiply(factor, factor, factor);
   }
}
