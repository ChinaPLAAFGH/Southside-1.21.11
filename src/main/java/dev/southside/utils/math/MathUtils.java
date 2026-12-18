package dev.southside.utils.math;

import java.security.SecureRandom;
import java.util.concurrent.ThreadLocalRandom;

public class MathUtils {
   public static final SecureRandom secureRandom = new SecureRandom();

   public static double getRandomInRange(double minimum, double maximum) {
      return new SecureRandom().nextDouble() * (maximum - minimum) + minimum;
   }

   public static double randomDouble(double minimum, double maximum) {
      return ThreadLocalRandom.current().nextDouble() * (maximum - minimum) + minimum;
   }

   public static float wrapAngle(float angleDegrees) {
      float wrapped = angleDegrees % 360.0F;
      if (wrapped >= 180.0F) {
         wrapped -= 360.0F;
      }

      if (wrapped < -180.0F) {
         wrapped += 360.0F;
      }

      return wrapped;
   }

   public static float clampAngle(float angleDegrees, float minimum, float maximum) {
      float wrapped = angleDegrees % 360.0F;
      if (wrapped >= 180.0F) {
         wrapped -= 360.0F;
      }

      if (wrapped < -180.0F) {
         wrapped += 360.0F;
      }

      return Math.max(minimum, Math.min(maximum, wrapped));
   }

   public static boolean approxEquals(double value, float expected) {
      double expectedDouble = (double)expected;
      return Math.abs(value - expectedDouble) < 1.0E-4;
   }

   public static double wrapAngleDouble(double angleDegrees) {
      double wrapped = angleDegrees % 360.0;
      if (wrapped >= 180.0) {
         wrapped -= 360.0;
      }

      if (wrapped < -180.0) {
         wrapped += 360.0;
      }

      return wrapped;
   }

   public static int randomInt(int minimum, int maximum) {
      return (int)(Math.random() * (double)(maximum - minimum) + (double)minimum);
   }

   public static double cosOfAngleDifference(float firstAngleDegrees, float secondAngleDegrees) {
      double firstRadians = Math.toRadians(firstAngleDegrees);
      double secondRadians = Math.toRadians(secondAngleDegrees);
      double firstCos = Math.cos(firstRadians);
      double firstSin = Math.sin(firstRadians);
      double secondCos = Math.cos(secondRadians);
      double secondSin = Math.sin(secondRadians);
      return firstCos * secondCos + firstSin * secondSin;
   }

   public static int clampInt(int value, int minimum, int maximum) {
      return Math.min(Math.max(value, minimum), maximum);
   }
}
