package dev.southside.utils.rotation;

import dev.southside.utils.math.AngleAdjustment;

public class YawSnapUtil {
   public static final int[] yawOffsets = new int[]{0, -45, 45, -90, 90, -180};

   public static AngleAdjustment snapYaw(double targetYaw, double baseYaw) {
      double wrappedTarget = wrapDegrees(targetYaw);
      double wrappedBase = wrapDegrees(baseYaw);
      double smallestDifference = Double.POSITIVE_INFINITY;
      int bestOffset = 0;
      double snappedYaw = wrappedBase;

      for (int offset : yawOffsets) {
         double candidateYaw = wrapDegrees(wrappedBase + (double)offset);
         double difference = angleDifference(candidateYaw, wrappedTarget);
         if (difference < smallestDifference) {
            smallestDifference = difference;
            bestOffset = offset;
            snappedYaw = candidateYaw;
         } else if (Math.abs(difference - smallestDifference) < 1.0E-9 && Math.abs(offset) < Math.abs(bestOffset)) {
            bestOffset = offset;
            snappedYaw = candidateYaw;
         }
      }

      return new AngleAdjustment(snappedYaw, bestOffset, smallestDifference);
   }

   public static double wrapDegrees(double angle) {
      return ((angle + 180.0) % 360.0 + 360.0) % 360.0 - 180.0;
   }

   public static double angleDifference(double firstAngle, double secondAngle) {
      return Math.abs(wrapDegrees(firstAngle - secondAngle));
   }
}
