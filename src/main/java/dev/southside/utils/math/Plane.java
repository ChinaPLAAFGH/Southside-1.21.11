package dev.southside.utils.math;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

public record Plane(Vec3 point, Vec3 normal) {
   public static Plane fromPointAndDirections(Vec3 point, Vec3 directionU, Vec3 directionV) {
      Vec3 normal = directionU.cross(directionV).normalize();
      if (Mth.equal(normal.lengthSqr(), 0.0)) {
         throw new IllegalArgumentException("Points must not be on the same line");
      } else {
         return new Plane(point, normal);
      }
   }

   public Line intersectPlane(Plane other) {
      double otherNormalX = other.normal.x;
      double otherNormalY = other.normal.y;
      double otherNormalZ = other.normal.z;
      double otherPlaneOffset = other.normal.dot(other.point);
      double normalX = this.normal.x;
      double normalY = this.normal.y;
      double normalZ = this.normal.z;
      double planeOffset = this.normal.dot(this.point);
      double xzDeterminant = normalX * otherNormalZ - otherNormalX * normalZ;
      double xyDeterminant = normalX * otherNormalY - otherNormalX * normalY;
      if (!Mth.equal(xzDeterminant, 0.0)) {
         return new Line(
            new Vec3((-otherPlaneOffset * normalZ + planeOffset * otherNormalZ) / xzDeterminant, 0.0, (otherPlaneOffset * normalX - planeOffset * otherNormalX) / xzDeterminant),
            new Vec3((-otherNormalZ * normalY + normalZ * otherNormalY) / xzDeterminant, 1.0, (otherNormalX * normalY - normalX * otherNormalY) / xzDeterminant)
         );
      } else {
         return !Mth.equal(xyDeterminant, 0.0)
            ? new Line(
               new Vec3((-otherPlaneOffset * normalY + planeOffset * otherNormalY) / xyDeterminant, (otherPlaneOffset * normalX - planeOffset * otherNormalX) / xyDeterminant, 0.0),
               new Vec3((-otherNormalY * normalZ + normalY * otherNormalZ) / xyDeterminant, (otherNormalX * normalZ - normalX * otherNormalZ) / xyDeterminant, 1.0)
            )
            : null;
      }
   }

   public static Plane fromPoints(Vec3 pointA, Vec3 pointB, Vec3 pointC) {
      Vec3 directionAB = pointB.subtract(pointA);
      Vec3 directionAC = pointC.subtract(pointA);
      return fromPointAndDirections(pointA, directionAB, directionAC);
   }

   public Double intersectLine(Line line) {
      double planeOffset = this.point.dot(this.normal);
      double directionDotNormal = line.direction.dot(this.normal);
      return Mth.equal(directionDotNormal, 0.0) ? null : (planeOffset - line.origin.dot(this.normal)) / directionDotNormal;
   }

   public Vec3 intersectWithLine(Line line) {
      Double parameter = this.intersectLine(line);
      return parameter != null ? line.getPointAlong(parameter) : null;
   }
}
