package dev.southside.utils.math;

import java.util.List;
import java.util.Random;

public class RandomUtils {
   public static Random random = new Random();
   public static Random savedRandom = new Random();

   public static <T> T randomElement(List<? extends T> values) {
      return values.isEmpty() ? null : values.get(random.nextInt(values.size()));
   }

   public static <T> T randomElement(T[] values) {
      return values.length == 0 ? null : values[random.nextInt(values.length)];
   }

   public static long randomIntBetween(int minimum, int maximum) {
      int value = maximum - minimum <= 0 ? minimum : minimum + random.nextInt(1, maximum - minimum);
      return (long) value;
   }

   public static double nextDouble(double minimum, double maximum) {
      return random.nextDouble() * (maximum - minimum) + minimum;
   }

   public static boolean nextBoolean() {
      return random.nextBoolean();
   }

   public static void nextBytes(byte[] bytes) {
      random.nextBytes(bytes);
   }

   public static float generateRandomFloat(float minimumMagnitude, float maximumMagnitude) {
      if (minimumMagnitude <= 0.0F || maximumMagnitude <= minimumMagnitude) {
         throw new IllegalArgumentException("minPrecision must be > 0 and maxPrecision > minPrecision");
      }
      if (random.nextBoolean()) {
         return -minimumMagnitude - random.nextFloat() * (maximumMagnitude - minimumMagnitude);
      }
      float value;
      do {
         value = -minimumMagnitude + random.nextFloat() * (maximumMagnitude + minimumMagnitude);
      } while (Math.abs(value) < minimumMagnitude);
      return value;
   }

   public static String randomDigits(int length) {
      return randomCharacters(length, "123456789");
   }

   public static String randomAlphanumeric(int length) {
      return randomCharacters(length, "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz");
   }

   public static String randomLowerAlphanumeric(int length) {
      return randomCharacters(length, "0123456789abcdefghijklmnopqrstuvwxyz");
   }

   public static String randomLowerHex(int length) {
      return randomCharacters(length, "0123456789abcdef");
   }

   public static String randomUpperHex(int length) {
      return randomCharacters(length, "1234567890ABCDEF");
   }

   public static String randomLetters(int length) {
      return randomCharacters(length, "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz");
   }

   private static String randomCharacters(int length, String alphabet) {
      StringBuilder result = new StringBuilder();
      for (int index = 0; index < length; index++) {
         result.append(alphabet.charAt(random.nextInt(alphabet.length())));
      }
      return result.toString();
   }

   public static void setSeed(long seed) {
      random = new Random(seed);
   }

   public static void saveRandom() {
      savedRandom = random;
   }

   public static void restoreRandom() {
      random = savedRandom;
   }
}
