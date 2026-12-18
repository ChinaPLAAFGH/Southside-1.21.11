package dev.southside.render.nanovg;

import java.awt.Color;
import org.lwjgl.nanovg.NVGColor;
import org.lwjgl.nanovg.NVGPaint;
import org.lwjgl.nanovg.NanoVG;

public class NanoVgPainter {
   public static void translate(float x, float y) {
      NanoVG.nvgSave(NanoVgCleanup.nvgContextHandle);
      NanoVG.nvgTranslate(NanoVgCleanup.nvgContextHandle, x, y);
   }

   public static void saveAndScissor(float x, float y, float width, float height) {
      NanoVG.nvgSave(NanoVgCleanup.nvgContextHandle);
      NanoVG.nvgScissor(NanoVgCleanup.nvgContextHandle, x, y, width, height);
   }

   public static void rotate(float centerX, float centerY, float degrees) {
      NanoVG.nvgSave(NanoVgCleanup.nvgContextHandle);
      NanoVG.nvgTranslate(NanoVgCleanup.nvgContextHandle, centerX, centerY);
      NanoVG.nvgRotate(NanoVgCleanup.nvgContextHandle, NanoVG.nvgDegToRad(degrees));
      NanoVG.nvgTranslate(NanoVgCleanup.nvgContextHandle, -centerX, -centerY);
   }

   public static void scaleX(float centerX, float centerY, float scale) {
      NanoVG.nvgSave(NanoVgCleanup.nvgContextHandle);
      NanoVG.nvgTranslate(NanoVgCleanup.nvgContextHandle, centerX, centerY);
      NanoVG.nvgScale(NanoVgCleanup.nvgContextHandle, scale, 1.0F);
      NanoVG.nvgTranslate(NanoVgCleanup.nvgContextHandle, -centerX, -centerY);
   }

   public static void scale(float centerX, float centerY, float scale) {
      NanoVG.nvgSave(NanoVgCleanup.nvgContextHandle);
      NanoVG.nvgTranslate(NanoVgCleanup.nvgContextHandle, centerX, centerY);
      NanoVG.nvgScale(NanoVgCleanup.nvgContextHandle, scale, scale);
      NanoVG.nvgTranslate(NanoVgCleanup.nvgContextHandle, -centerX, -centerY);
   }

   public static void restore() {
      NanoVG.nvgRestore(NanoVgCleanup.nvgContextHandle);
   }

   public static void closePath() {
      NanoVG.nvgClosePath(NanoVgCleanup.nvgContextHandle);
   }

   public static void strokePolyline(float[] points, int rgb, float width) {
      if (points.length < 4) {
         throw new IllegalArgumentException("At least two points are required to render a line.");
      }
      NanoVG.nvgBeginPath(NanoVgCleanup.nvgContextHandle);
      setStrokeColor(new Color(rgb));
      NanoVG.nvgStrokeWidth(NanoVgCleanup.nvgContextHandle, width);
      NanoVG.nvgMoveTo(NanoVgCleanup.nvgContextHandle, points[0], points[1]);
      for (int index = 2; index < points.length; index += 2) {
         NanoVG.nvgLineTo(NanoVgCleanup.nvgContextHandle, points[index], points[index + 1]);
      }
      NanoVG.nvgStroke(NanoVgCleanup.nvgContextHandle);
   }

   public static void fillRect(float x, float y, float width, float height, Color color) {
      NanoVG.nvgBeginPath(NanoVgCleanup.nvgContextHandle);
      NanoVG.nvgRect(NanoVgCleanup.nvgContextHandle, x, y, width, height);
      setFillColor(color);
      NanoVG.nvgFill(NanoVgCleanup.nvgContextHandle);
   }

   public static void fillRoundedRectVarying(
      float x, float y, float width, float height,
      float topLeft, float topRight, float bottomRight, float bottomLeft, Color color
   ) {
      NanoVG.nvgBeginPath(NanoVgCleanup.nvgContextHandle);
      ContinuousCorners.rect(
         NanoVgCleanup.nvgContextHandle, x, y, width, height, topLeft, topRight, bottomRight, bottomLeft
      );
      setFillColor(color);
      NanoVG.nvgFill(NanoVgCleanup.nvgContextHandle);
   }

   public static void fillCircle(float centerX, float centerY, float radius, Color color) {
      NanoVG.nvgBeginPath(NanoVgCleanup.nvgContextHandle);
      NanoVG.nvgCircle(NanoVgCleanup.nvgContextHandle, centerX, centerY, radius);
      setFillColor(color);
      NanoVG.nvgFill(NanoVgCleanup.nvgContextHandle);
   }

   public static void fillRing(float centerX, float centerY, float outerRadius, float innerRadius, Color color) {
      if (!(innerRadius <= 0.0F) && !(outerRadius <= innerRadius)) {
         NanoVG.nvgBeginPath(NanoVgCleanup.nvgContextHandle);
         NanoVG.nvgArc(NanoVgCleanup.nvgContextHandle, centerX, centerY, outerRadius, 0.0F, (float)(Math.PI * 2), NanoVG.NVG_CW);
         NanoVG.nvgArc(NanoVgCleanup.nvgContextHandle, centerX, centerY, innerRadius, 0.0F, (float)(Math.PI * 2), NanoVG.NVG_CCW);
         setFillColor(color);
         NanoVG.nvgFill(NanoVgCleanup.nvgContextHandle);
         closePath();
      }
   }

   public static void fillAndStrokeRoundedRect(
      float x, float y, float width, float height, float radius, float strokeWidth, Color fillColor, Color strokeColor
   ) {
      NanoVG.nvgBeginPath(NanoVgCleanup.nvgContextHandle);
      ContinuousCorners.rect(NanoVgCleanup.nvgContextHandle, x, y, width, height, radius);
      setFillColor(fillColor);
      NanoVG.nvgFill(NanoVgCleanup.nvgContextHandle);
      closePath();
      setStrokeColor(strokeColor);
      NanoVG.nvgStrokeWidth(NanoVgCleanup.nvgContextHandle, strokeWidth);
      NanoVG.nvgStroke(NanoVgCleanup.nvgContextHandle);
   }

   public static void fillLinearGradientRect(
      float x, float y, float width, float height, Color endColor, Color startColor
   ) {
      float endX = x + width;
      float endY = y + height;
      NVGPaint paint = NVGPaint.calloc();
      long context = NanoVgCleanup.nvgContextHandle;
      try (paint; NVGColor start = toNvgColor(startColor); NVGColor end = toNvgColor(endColor)) {
         NanoVG.nvgLinearGradient(context, x, y, endX, endY, start, end, paint);
         NanoVG.nvgBeginPath(NanoVgCleanup.nvgContextHandle);
         NanoVG.nvgRect(NanoVgCleanup.nvgContextHandle, x, y, width, height);
         NanoVG.nvgFillPaint(NanoVgCleanup.nvgContextHandle, paint);
         NanoVG.nvgFill(NanoVgCleanup.nvgContextHandle);
      }
   }

   public static void fillLinearGradientRoundedRect(
      float x, float y, float width, float height, float radius, Color endColor, Color startColor
   ) {
      float endX = x + width;
      float endY = y + height;
      NVGPaint paint = NVGPaint.calloc();
      long context = NanoVgCleanup.nvgContextHandle;
      try (paint; NVGColor start = toNvgColor(startColor); NVGColor end = toNvgColor(endColor)) {
         NanoVG.nvgLinearGradient(context, x, y, endX, endY, start, end, paint);
         NanoVG.nvgBeginPath(NanoVgCleanup.nvgContextHandle);
         ContinuousCorners.rect(NanoVgCleanup.nvgContextHandle, x, y, width, height, radius);
         NanoVG.nvgFillPaint(NanoVgCleanup.nvgContextHandle, paint);
         NanoVG.nvgFill(NanoVgCleanup.nvgContextHandle);
      }
   }

   private static NVGColor toNvgColor(Color color) {
      NVGColor result = NVGColor.calloc();
      return result.r((float)color.getRed() / 255.0F)
         .g((float)color.getGreen() / 255.0F)
         .b((float)color.getBlue() / 255.0F)
         .a((float)color.getAlpha() / 255.0F);
   }

   private static void setFillColor(Color color) {
      try (NVGColor fill = toNvgColor(color)) {
         NanoVG.nvgFillColor(NanoVgCleanup.nvgContextHandle, fill);
      }
   }

   public static void setStrokeColor(Color color) {
      try (NVGColor stroke = toNvgColor(color)) {
         NanoVG.nvgStrokeColor(NanoVgCleanup.nvgContextHandle, stroke);
      }
   }
}
