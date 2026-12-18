package dev.southside.utils.math;

public class AxisAlignedBox {
   public static boolean contains(double x, double y, int minX, int minY, int maxX, int maxY) {
      return x > (double)minX && x < (double)maxX && y > (double)minY && y < (double)maxY;
   }

   public static boolean isInsideBoundsFloat(double x, double y, float minX, float minY, float maxX, float maxY) {
      return x > (double)minX && x < (double)maxX && y > (double)minY && y < (double)maxY;
   }
}
