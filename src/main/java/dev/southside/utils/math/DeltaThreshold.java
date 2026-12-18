package dev.southside.utils.math;

public class DeltaThreshold {
   private static final double EPSILON = 1.0E-5;
   private static final double LARGE_DELTA = 1.0;

   public static boolean isSuspicious(double axisDelta, double otherAxisDelta) {
      return axisDelta < EPSILON && otherAxisDelta > LARGE_DELTA;
   }
}
