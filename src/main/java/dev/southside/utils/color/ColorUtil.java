package dev.southside.utils.color;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.util.regex.Pattern;

public class ColorUtil {
   public static Pattern formatCodePattern = Pattern.compile("(?i)§[0-9A-FK-OR]");

   public static Color scaleRgb(Color color, float rgbFactor) {
      return new Color(
         Math.max((int)(color.getRed() * rgbFactor), 0),
         Math.max((int)(color.getGreen() * rgbFactor), 0),
         Math.max((int)(color.getBlue() * rgbFactor), 0),
         color.getAlpha()
      );
   }

   public static int extractChannel(int packedValue, int shift) {
      return packedValue >> shift & 0xFF;
   }

   public static Color fromHsl(float[] hsl) {
      float red;
      float green;
      float blue;
      if (hsl[1] == 0.0F) {
         blue = 1.0F;
         green = blue;
         red = blue;
      } else {
         float upperComponent = hsl[2] < 0.5 ? hsl[2] * (1.0F + hsl[1]) : hsl[2] + hsl[1] - hsl[2] * hsl[1];

         float lowerComponent = 2.0F * hsl[2] - upperComponent;
         red = hueToRgb(lowerComponent, upperComponent, hsl[0] + 0.33333334F);
         green = hueToRgb(lowerComponent, upperComponent, hsl[0]);
         blue = hueToRgb(lowerComponent, upperComponent, hsl[0] - 0.33333334F);
      }

      red *= 255.0F;
      green *= 255.0F;
      blue *= 255.0F;
      return new Color((int)red, (int)green, (int)blue);
   }

   public static float lerpFloat(float start, float end, double progress) {
      return lerpDouble(start, end, (float)progress).floatValue();
   }

   public static Double lerpDouble(double start, double end, double progress) {
      return start + (end - start) * progress;
   }

   public static Color mixRgbUnclamped(Color startColor, Color endColor, float progress) {
      return new Color(
         startColor.getRed() + (int)((endColor.getRed() - startColor.getRed()) * progress),
         startColor.getGreen() + (int)((endColor.getGreen() - startColor.getGreen()) * progress),
         startColor.getBlue() + (int)((endColor.getBlue() - startColor.getBlue()) * progress),
         startColor.getAlpha() + (int)((endColor.getAlpha() - startColor.getAlpha()) * progress)
      );
   }

   public static int withAlphaInt(int rgb, int alpha) {
      int red = rgb >> 16 & 0xFF;
      int green = rgb >> 8 & 0xFF;
      int blue = rgb & 0xFF;
      return (alpha & 0xFF) << 24 | (red & 0xFF) << 16 | (green & 0xFF) << 8 | blue & 0xFF;
   }

   public static int invertArgbInt(int argb) {
      int blue = 255 - extractChannel(argb, 0);
      int green = 255 - extractChannel(argb, 8);
      int red = 255 - extractChannel(argb, 16);
      int alpha = extractChannel(argb, 24);
      return blue + (green << 8) + (red << 16) + (alpha << 24);
   }

   public static int toArgbFloat(float blue, float green, float red, float alpha) {
      return toArgb((int)(blue * 255.0F), (int)(green * 255.0F), (int)(red * 255.0F), (int)(alpha * 255.0F));
   }

   public static int blendRgb(int startRgb, int endRgb, float progress) {
      float clampedProgress = Math.min(1.0F, Math.max(0.0F, progress));
      Color startColor = new Color(startRgb);
      Color endColor = new Color(endRgb);
      return mixRgb(startColor, endColor, clampedProgress).getRGB();
   }

   public static Color invertArgb(Color color) {
      return new Color(invertArgbInt(color.getRGB()));
   }

   public static Color scaleAlpha(Color color, float alphaFactor) {
      float clampedFactor = Math.min(1.0F, Math.max(0.0F, alphaFactor));
      return new Color(color.getRed(), color.getGreen(), color.getBlue(), (int)(color.getAlpha() * clampedFactor));
   }

   public static int withAlphaFactor(int rgb, float alphaFactor) {
      Color baseColor = new Color(rgb);
      return scaleAlpha(baseColor, alphaFactor).getRGB();
   }

   public static Color withAlpha2(Color color, int alpha) {
      return new Color(color.getRed(), color.getGreen(), color.getBlue(), alpha);
   }

   public static int lerpInt(int start, int end, double progress) {
      return lerpDouble(start, end, (float)progress).intValue();
   }

   public static Color mixRgb(Color startColor, Color endColor, float progress) {
      float clampedProgress = Math.min(1.0F, Math.max(0.0F, progress));
      return new Color(
         lerpInt(startColor.getRed(), endColor.getRed(), clampedProgress),
         lerpInt(startColor.getGreen(), endColor.getGreen(), clampedProgress),
         lerpInt(startColor.getBlue(), endColor.getBlue(), clampedProgress),
         lerpInt(startColor.getAlpha(), endColor.getAlpha(), clampedProgress)
      );
   }

   public static int mixRgbInt(Color startColor, Color endColor, float progress) {
      float clampedProgress = Math.min(1.0F, Math.max(0.0F, progress));
      return mixRgb(startColor, endColor, clampedProgress).getRGB();
   }

   public static Color grayWithAlpha(int gray, float alphaFraction) {
      float clampedAlpha = Math.min(1.0F, Math.max(0.0F, alphaFraction));
      return new Color(gray, gray, gray, (int)(255.0F * clampedAlpha));
   }

   public static Color mixRgbToColor(Color startColor, Color endColor, float progress) {
      return new Color(mixRgbInt(startColor, endColor, 255.0F * progress / 255.0F));
   }

   public static Color withAlphaFraction(Color color, float alphaFraction) {
      return new Color(color.getRed(), color.getGreen(), color.getBlue(), Math.round(alphaFraction * 255.0F));
   }

   public static Color rainbowColor(long timeValue, int phaseIndex, float saturation, float brightness) {
      Color rainbow = new Color(Color.HSBtoRGB((timeValue + phaseIndex * -3000000.0F) / 2.0F / 1.0E9F, saturation, brightness));
      return new Color(
         rainbow.getRed() / 255.0F * 1.0F,
         rainbow.getGreen() / 255.0F * 1.0F,
         rainbow.getBlue() / 255.0F * 1.0F,
         rainbow.getAlpha() / 255.0F
      );
   }

   public static float hueToRgb(float lowerComponent, float upperComponent, float hue) {
      float wrappedHue = hue;
      if (hue < 0.0F) {
         wrappedHue = hue + 1.0F;
      }

      if (wrappedHue > 1.0F) {
         wrappedHue--;
      }

      if (wrappedHue < 0.16666667F) {
         return lowerComponent + (upperComponent - lowerComponent) * 6.0F * wrappedHue;
      } else if (wrappedHue < 0.5F) {
         return upperComponent;
      } else {
         return wrappedHue < 0.6666667F ? lowerComponent + (upperComponent - lowerComponent) * (0.6666667F - wrappedHue) * 6.0F : lowerComponent;
      }
   }

   public static String stripFormatCodes(String text) {
      return formatCodePattern.matcher(text).replaceAll("");
   }

   public static Color[] rotateHuePair(Color color) {
      Color[] huePair = new Color[2];
      float[] hsb = Color.RGBtoHSB(color.getRed(), color.getGreen(), color.getBlue(), null);
      float hueOffset = 0.083333336F;
      float positiveHue = hsb[0] + hueOffset;
      huePair[0] = new Color(Color.HSBtoRGB(positiveHue, hsb[1], hsb[2]));
      float negativeHue = hsb[0] - hueOffset;
      huePair[1] = new Color(Color.HSBtoRGB(negativeHue, hsb[1], hsb[2]));
      return huePair;
   }

   public static Color averageColor(BufferedImage image, int width, int height, int pixelStep) {
      int[] channels = new int[3];
      for (int x = 0; x < width; x += pixelStep) {
         for (int y = 0; y < height; y += pixelStep) {
            Color pixel = new Color(image.getRGB(x, y));
            channels[0] += pixel.getRed();
            channels[1] += pixel.getGreen();
            channels[2] += pixel.getBlue();
         }
      }

      int sampleCount = width * height / (pixelStep * pixelStep);
      return new Color(channels[0] / sampleCount, channels[1] / sampleCount, channels[2] / sampleCount);
   }

   public static Color randomColor() {
      return new Color(Color.HSBtoRGB((float)Math.random(), (float)(0.5 + Math.random() / 2.0), (float)(0.5 + Math.random() / 2.0)));
   }

   public static Color withAlpha(Color color, int alpha) {
      return new Color(color.getRed(), color.getGreen(), color.getBlue(), alpha);
   }

   public static int toArgb(int blue, int green, int red, int alpha) {
      return (alpha & 0xFF) << 24 | (red & 0xFF) << 16 | (green & 0xFF) << 8 | blue & 0xFF;
   }

   public static Color gray(int gray) {
      return grayWithAlpha(gray, 1.0F);
   }

}
