package dev.southside.utils.render;

import java.awt.Color;
import net.minecraft.util.Mth;

public class ColorUtil {
   private static final float[] HEALTH_FRACTIONS = {0.0F, 0.3F, 0.7F, 1.0F};
   private static final Color[] HEALTH_COLORS = {Color.RED, Color.RED, Color.YELLOW, Color.GREEN};

   public static Color getHealthColor(float health, float maxHealth) {
      float scaledHealth = health * (20.0F / maxHealth);
      float fraction = Mth.clamp(scaledHealth / 20.0F, 0.0F, 1.0F);
      int[] segment = findGradientSegment(HEALTH_FRACTIONS, fraction);
      float start = HEALTH_FRACTIONS[segment[0]];
      float end = HEALTH_FRACTIONS[segment[1]];
      float progress = (fraction - start) / (end - start);
      return blend(HEALTH_COLORS[segment[0]], HEALTH_COLORS[segment[1]], 1.0F - progress).brighter();
   }

   public static Color withAlpha(Color color, int alpha) {
      return new Color(color.getRed(), color.getGreen(), color.getBlue(), Mth.clamp(alpha, 0, 255));
   }

   public static Color blend(Color firstColor, Color secondColor, float firstWeight) {
      float secondWeight = 1.0F - firstWeight;
      float[] firstComponents = firstColor.getColorComponents(null);
      float[] secondComponents = secondColor.getColorComponents(null);
      float red = firstComponents[0] * firstWeight + secondComponents[0] * secondWeight;
      float green = firstComponents[1] * firstWeight + secondComponents[1] * secondWeight;
      float blue = firstComponents[2] * firstWeight + secondComponents[2] * secondWeight;
      red = Math.min(255.0F, Math.max(0.0F, red));
      green = Math.min(255.0F, Math.max(0.0F, green));
      blue = Math.min(255.0F, Math.max(0.0F, blue));
      return new Color(red, green, blue);
   }

   public static int[] findGradientSegment(float[] positions, float position) {
      int[] segmentIndices = new int[2];
      int upperIndex = 0;

      while (upperIndex < positions.length && positions[upperIndex] <= position) {
         upperIndex++;
      }

      if (upperIndex >= positions.length) {
         upperIndex = positions.length - 1;
      }

      segmentIndices[0] = upperIndex - 1;
      segmentIndices[1] = upperIndex;
      return segmentIndices;
   }

   public static Color withAlphaScaled(Color color, float alphaFactor) {
      alphaFactor = Math.min(1.0F, Math.max(0.0F, alphaFactor));
      return new Color(color.getRed(), color.getGreen(), color.getBlue(), (int)((float)color.getAlpha() * alphaFactor));
   }

   public static int withAlphaScaledRgb(int rgb, float alphaFactor) {
      Color baseColor = new Color(rgb);
      return withAlphaScaled(baseColor, alphaFactor).getRGB();
   }
}
