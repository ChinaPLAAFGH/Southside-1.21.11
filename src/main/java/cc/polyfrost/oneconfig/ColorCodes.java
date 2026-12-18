package cc.polyfrost.oneconfig;

public final class ColorCodes {
   public static final int[] colorCode = setupMinecraftColorcodes();

   private static int[] setupMinecraftColorcodes() {
      int[] colors = new int[32];

      for (int index = 0; index < 32; index++) {
         int brightness = (index >> 3 & 1) * 85;
         int red = (index >> 2 & 1) * 170 + brightness;
         int green = (index >> 1 & 1) * 170 + brightness;
         int blue = (index & 1) * 170 + brightness;
         if (index == 6) {
            red += 85;
         }

         if (index >= 16) {
            red /= 4;
            green /= 4;
            blue /= 4;
         }

         colors[index] = (red & 0xFF) << 16 | (green & 0xFF) << 8 | blue & 0xFF;
      }

      return colors;
   }
}
