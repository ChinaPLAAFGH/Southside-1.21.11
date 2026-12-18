package dev.southside.utils.color;

import java.awt.Color;

public class GradientUtil {
   public static Color animatedGradient(int millisPerDegree, int phaseOffset, Color firstColor, Color secondColor, boolean useHsb) {
      int cycleDegrees = (int)((System.currentTimeMillis() / millisPerDegree + phaseOffset) % 360L);
      int foldedDegrees = cycleDegrees >= 180 ? 360 - cycleDegrees : cycleDegrees;

      cycleDegrees = foldedDegrees * 2;
      return useHsb ? mixHsb(firstColor, secondColor, cycleDegrees / 360.0F) : mixRgb(firstColor, secondColor, cycleDegrees / 360.0F);
   }

   public static Color mixHalf(Color firstColor, Color secondColor) {
      return mixUnclamped(firstColor, secondColor, 0.5);
   }

   public static Color withAlphaFactor(Color color, float alphaFraction) {
      return withAlpha(color, (int)(alphaFraction * 255.0F));
   }

   public static Double lerpDouble(double start, double end, double progress) {
      return start + (end - start) * progress;
   }

   public static Color rainbow(int millisPerDegree, float saturation, int alpha, int phaseOffset) {
      int hueDegrees = (int)((System.currentTimeMillis() / millisPerDegree + phaseOffset) % 360L);
      float hue = hueDegrees / 360.0F;
      Color hueColor = new Color(Color.HSBtoRGB(hue, saturation, 1.0F));
      return new Color(hueColor.getRed(), hueColor.getGreen(), hueColor.getBlue(), alpha);
   }

   public static Color withAlpha(Color color, int alpha) {
      return new Color(color.getRed(), color.getGreen(), color.getBlue(), alpha);
   }

   public static float lerpFloat(float start, float end, double progress) {
      return lerpDouble(start, end, (float)progress).floatValue();
   }

   public static Color withAlphaFromArgb(int rgb, float alphaFraction) {
      return withAlphaFactor(new Color(rgb), alphaFraction);
   }

   public static int lerpInt(int start, int end, double progress) {
      return lerpDouble(start, end, (float)progress).intValue();
   }

   public static Color withAlphaInt(int rgb, int alpha) {
      return withAlpha(new Color(rgb), alpha);
   }

   public static Color mixHsb(Color startColor, Color endColor, float progress) {
      progress = Math.min(1.0F, Math.max(0.0F, progress));
      float[] startHsb = Color.RGBtoHSB(startColor.getRed(), startColor.getGreen(), startColor.getBlue(), null);
      float[] endHsb = Color.RGBtoHSB(endColor.getRed(), endColor.getGreen(), endColor.getBlue(), null);
      Color mixedColor = Color.getHSBColor(
         lerpFloat(startHsb[0], endHsb[0], progress), lerpFloat(startHsb[1], endHsb[1], progress), lerpFloat(startHsb[2], endHsb[2], progress)
      );
      return withAlphaFactor(mixedColor, lerpInt(startColor.getAlpha(), endColor.getAlpha(), progress) / 255.0F);
   }

   public static Color mixUnclamped(Color firstColor, Color secondColor, double firstColorWeight) {
      float firstWeight = (float)firstColorWeight;
      float secondWeight = 1.0F - firstWeight;
      float[] firstComponents = new float[3];
      float[] secondComponents = new float[3];
      firstColor.getColorComponents(firstComponents);
      secondColor.getColorComponents(secondComponents);
      return new Color(firstComponents[0] * firstWeight + secondComponents[0] * secondWeight, firstComponents[1] * firstWeight + secondComponents[1] * secondWeight, firstComponents[2] * firstWeight + secondComponents[2] * secondWeight);
   }

   public static Color mixRgb(Color startColor, Color endColor, float progress) {
      progress = Math.min(1.0F, Math.max(0.0F, progress));
      return new Color(
         lerpInt(startColor.getRed(), endColor.getRed(), progress),
         lerpInt(startColor.getGreen(), endColor.getGreen(), progress),
         lerpInt(startColor.getBlue(), endColor.getBlue(), progress),
         lerpInt(startColor.getAlpha(), endColor.getAlpha(), progress)
      );
   }
}
