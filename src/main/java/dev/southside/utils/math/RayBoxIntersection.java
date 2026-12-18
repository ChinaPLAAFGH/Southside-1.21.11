package dev.southside.utils.math;

import dev.southside.utils.types.Rotation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public class RayBoxIntersection {
   public static double clampMax(double value, double minimum, double maximum) {
      return value <= minimum ? minimum : Math.min(value, maximum);
   }

   public static Vec3 intersectPlaneZ(Vec3 segmentStart, Vec3 segmentEnd, double planeZ) {
      double deltaX = segmentEnd.x - segmentStart.x;
      double deltaY = segmentEnd.y - segmentStart.y;
      double deltaZ = segmentEnd.z - segmentStart.z;
      if (deltaZ * deltaZ < 1.0E-7F) {
         return null;
      } else {
         double segmentFraction = (planeZ - segmentStart.z) / deltaZ;
         return segmentFraction >= 0.0 && segmentFraction <= 1.0 ? new Vec3(segmentStart.x + deltaX * segmentFraction, segmentStart.y + deltaY * segmentFraction, segmentStart.z + deltaZ * segmentFraction) : null;
      }
   }

   public static Vec3 intersectPlaneY(Vec3 segmentStart, Vec3 segmentEnd, double planeY) {
      double deltaX = segmentEnd.x - segmentStart.x;
      double deltaY = segmentEnd.y - segmentStart.y;
      double deltaZ = segmentEnd.z - segmentStart.z;
      if (deltaY * deltaY < 1.0E-7F) {
         return null;
      } else {
         double segmentFraction = (planeY - segmentStart.y) / deltaY;
         return segmentFraction >= 0.0 && segmentFraction <= 1.0 ? new Vec3(segmentStart.x + deltaX * segmentFraction, segmentStart.y + deltaY * segmentFraction, segmentStart.z + deltaZ * segmentFraction) : null;
      }
   }

   public static BlockHitResult raycastBox(AABB box, Vec3 rayStart, Rotation rotation, double maxDistance) {
      float negativeYawCos = Mth.cos(-rotation.yaw * (float) (Math.PI / 180.0));
      float negativeYawSin = Mth.sin(-rotation.yaw * (float) (Math.PI / 180.0));
      float pitchCos = Mth.cos(rotation.pitch * (float) (Math.PI / 180.0));
      float pitchSin = Mth.sin(rotation.pitch * (float) (Math.PI / 180.0));
      Vec3 rayDirection = new Vec3((double)(negativeYawSin * pitchCos), (double)(-pitchSin), (double)(negativeYawCos * pitchCos));
      Vec3 rayEnd = rayStart.add(rayDirection.x * maxDistance, rayDirection.y * maxDistance, rayDirection.z * maxDistance);
      Vec3 westHit = intersectPlaneX(rayStart, rayEnd, box.minX);
      Vec3 eastHit = intersectPlaneX(rayStart, rayEnd, box.maxX);
      Vec3 downHit = intersectPlaneY(rayStart, rayEnd, box.minY);
      Vec3 upHit = intersectPlaneY(rayStart, rayEnd, box.maxY);
      Vec3 northHit = intersectPlaneZ(rayStart, rayEnd, box.minZ);
      Vec3 southHit = intersectPlaneZ(rayStart, rayEnd, box.maxZ);
      if (!isWithinYzBounds(box, westHit)) {
         westHit = null;
      }

      if (!isWithinYzBounds(box, eastHit)) {
         eastHit = null;
      }

      if (!isWithinXzBounds(box, downHit)) {
         downHit = null;
      }

      if (!isWithinXzBounds(box, upHit)) {
         upHit = null;
      }

      if (!isWithinXyBounds(box, northHit)) {
         northHit = null;
      }

      if (!isWithinXyBounds(box, southHit)) {
         southHit = null;
      }

      Vec3 closestHit = westHit;

      if (eastHit != null && (closestHit == null || rayStart.distanceToSqr(eastHit) < rayStart.distanceToSqr(closestHit))) {
         closestHit = eastHit;
      }

      if (downHit != null && (closestHit == null || rayStart.distanceToSqr(downHit) < rayStart.distanceToSqr(closestHit))) {
         closestHit = downHit;
      }

      if (upHit != null && (closestHit == null || rayStart.distanceToSqr(upHit) < rayStart.distanceToSqr(closestHit))) {
         closestHit = upHit;
      }

      if (northHit != null && (closestHit == null || rayStart.distanceToSqr(northHit) < rayStart.distanceToSqr(closestHit))) {
         closestHit = northHit;
      }

      if (southHit != null && (closestHit == null || rayStart.distanceToSqr(southHit) < rayStart.distanceToSqr(closestHit))) {
         closestHit = southHit;
      }

      if (closestHit == null) {
         return null;
      } else {
         Direction hitFace;
         if (closestHit == westHit) {
            hitFace = Direction.WEST;
         } else if (closestHit == eastHit) {
            hitFace = Direction.EAST;
         } else if (closestHit == downHit) {
            hitFace = Direction.DOWN;
         } else if (closestHit == upHit) {
            hitFace = Direction.UP;
         } else if (closestHit == northHit) {
            hitFace = Direction.NORTH;
         } else {
            hitFace = Direction.SOUTH;
         }

         return new BlockHitResult(closestHit, hitFace, BlockPos.ZERO, false);
      }
   }

   public static boolean isWithinXyBounds(AABB box, Vec3 point) {
      return point != null && (point.x >= box.minX && point.x <= box.maxX && point.y >= box.minY && point.y <= box.maxY);
   }

   public static boolean isWithinXzBounds(AABB box, Vec3 point) {
      return point != null && (point.x >= box.minX && point.x <= box.maxX && point.z >= box.minZ && point.z <= box.maxZ);
   }

   public static Vec3 clampToBox(Vec3 point, AABB box) {
      double clampedX = Mth.clamp(point.x, box.minX, box.maxX);
      double clampedY = Mth.clamp(point.y, box.minY, box.maxY);
      double clampedZ = Mth.clamp(point.z, box.minZ, box.maxZ);
      return new Vec3(clampedX, clampedY, clampedZ);
   }

   public static boolean isWithinYzBounds(AABB box, Vec3 point) {
      return point != null && (point.y >= box.minY && point.y <= box.maxY && point.z >= box.minZ && point.z <= box.maxZ);
   }

   public static Vec3 intersectPlaneX(Vec3 segmentStart, Vec3 segmentEnd, double planeX) {
      double deltaX = segmentEnd.x - segmentStart.x;
      double deltaY = segmentEnd.y - segmentStart.y;
      double deltaZ = segmentEnd.z - segmentStart.z;
      if (deltaX * deltaX < 1.0E-7F) {
         return null;
      } else {
         double segmentFraction = (planeX - segmentStart.x) / deltaX;
         return segmentFraction >= 0.0 && segmentFraction <= 1.0 ? new Vec3(segmentStart.x + deltaX * segmentFraction, segmentStart.y + deltaY * segmentFraction, segmentStart.z + deltaZ * segmentFraction) : null;
      }
   }
}
