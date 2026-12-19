/*
 * This file is part of OneConfig.
 * OneConfig - Next Generation Config Library for Minecraft: Java Edition
 * Copyright (C) 2021~2023 Polyfrost.
 *   <https://polyfrost.cc> <https://github.com/Polyfrost/>
 *
 * DO NOT ALTER OR REMOVE COPYRIGHT NOTICES OR THIS FILE HEADER.
 *
 *   OneConfig is licensed under the terms of version 3 of the GNU Lesser
 * General Public License as published by the Free Software Foundation, AND
 * under the Additional Terms Applicable to OneConfig, as published by Polyfrost,
 * either version 1.0 of the Additional Terms, or (at your option) any later
 * version.
 *
 *   This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * Lesser General Public License for more details.
 *
 *   You should have received a copy of the GNU Lesser General Public
 * License.  If not, see <https://www.gnu.org/licenses/>. You should
 * have also received a copy of the Additional Terms Applicable
 * to OneConfig, as published by Polyfrost. If not, see
 * <https://polyfrost.cc/legal/oneconfig/additional-terms>
 */

package cc.polyfrost.oneconfig.internal.renderer;

import cc.polyfrost.oneconfig.ColorCodes;
import cc.polyfrost.oneconfig.config.data.InfoType;
import cc.polyfrost.oneconfig.gui.OneConfigGui;
import cc.polyfrost.oneconfig.internal.assets.Colors;
import cc.polyfrost.oneconfig.internal.assets.SVGs;
import cc.polyfrost.oneconfig.libs.universal.UResolution;
import cc.polyfrost.oneconfig.platform.Platform;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.TextRenderer;
import cc.polyfrost.oneconfig.renderer.asset.AssetHelper;
import cc.polyfrost.oneconfig.renderer.asset.Image;
import cc.polyfrost.oneconfig.renderer.asset.SVG;
import cc.polyfrost.oneconfig.renderer.font.Font;
import cc.polyfrost.oneconfig.utils.IOUtils;
import cc.polyfrost.oneconfig.utils.InputHandler;
import cc.polyfrost.oneconfig.utils.NetworkUtils;
import cc.polyfrost.oneconfig.utils.color.ColorUtils;
import cc.polyfrost.oneconfig.events.EventManager;
import dev.southside.event.Stage;
import cc.polyfrost.oneconfig.events.event.FramebufferRenderEvent;
import dev.southside.orbit.EventHandler;
import dev.southside.render.nanovg.NanoVgCleanup;
import dev.southside.utils.render.GlStateStack;
import java.awt.Color;
import java.nio.ByteBuffer;
import java.util.function.LongConsumer;
import org.lwjgl.BufferUtils;
import org.lwjgl.nanovg.NVGColor;
import org.lwjgl.nanovg.NVGPaint;
import org.lwjgl.nanovg.NanoVG;
import org.lwjgl.nanovg.NanoVGGL3;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.system.MemoryStack;

public final class NanoVGHelperImpl implements NanoVGHelper {
   public long nvgContext = NanoVgCleanup.nvgContextHandle;
   public static int[] readbackRegion;
   public static int[] readbackPixels = new int[]{0};
   public boolean nvgFrameActive = false;
   public boolean framePendingClose = false;
   public float globalAlpha = 1.0F;

   public NanoVGHelperImpl() {
      EventManager.INSTANCE.register(new NanoVGHelperImpl.RenderFrameStateListener());
   }

   @Override
   public void setupAndDraw(LongConsumer drawCallback) {
      this.setupAndDraw(false, drawCallback);
   }

   @Override
   public void setupAndDraw(boolean useScaledCoordinates, LongConsumer drawCallback) {
      setupAndDraw(() -> renderFrame(useScaledCoordinates, drawCallback));
   }

   private void setupAndDraw(Runnable drawFrame) {
      this.nvgFrameActive = true;
      if (this.nvgContext == -1L) {
         this.nvgContext = NanoVGGL3.nvgCreate(NanoVGGL3.NVG_ANTIALIAS);
         if (this.nvgContext == -1L) {
            throw new RuntimeException("Failed to create nvg context");
         }
      }

      try {
         dev.southside.utils.render.NanoVgGuiLayers.draw(() -> {
            Platform.getGLPlatform().runTask(drawFrame);
            readRequestedPixels();
         });
      } catch (Exception exception) {
         exception.printStackTrace();
      }

   }

   @Override
   public void setupAndDraw(float pixelRatio, LongConsumer drawCallback) {
      setupAndDraw(() -> renderFrame(pixelRatio, drawCallback));
   }

   public void renderFrame(boolean useScaledCoordinates, LongConsumer drawCallback) {
      if (useScaledCoordinates) {
         renderFrame((float)UResolution.getScaledWidth(), (float)UResolution.getScaledHeight(), UResolution.getScaleFactor(), drawCallback);
      } else {
         renderFrame((float)UResolution.getWindowWidth(), (float)UResolution.getWindowHeight(), 1.0F, drawCallback);
      }
   }

   private void renderFrame(float width, float height, float pixelRatio, LongConsumer drawCallback) {
      long context = this.nvgContext;
      GlStateStack.push();
      try {
         // Minecraft 1.21.11 binds sampler objects; NanoVG owns the filtering on its font/image textures.
         // A leftover mipmapped sampler makes its single-level glyph atlas incomplete.
         org.lwjgl.opengl.GL33C.glBindSampler(0, 0);
         NanoVG.nvgSave(context);
         try {
            dev.southside.utils.render.GlassBackdrop.setCanvasSize(width, height);
            NanoVG.nvgBeginFrame(context, width, height, pixelRatio);
            try {
               drawCallback.accept(context);
            } finally {
               NanoVG.nvgEndFrame(context);
            }
         } finally {
            NanoVG.nvgRestore(context);
         }
      } finally {
         GlStateStack.pop();
      }
   }

   public void renderFrame(float pixelRatio, LongConsumer drawCallback) {
      renderFrame((float)UResolution.getWindowWidth() / pixelRatio,
         (float)UResolution.getWindowHeight() / pixelRatio, pixelRatio, drawCallback);
   }

   private void readRequestedPixels() {
      if (readbackRegion != null) {
         int pixelCount = readbackRegion[2] * readbackRegion[3];
         readbackPixels = new int[pixelCount];
         ByteBuffer pixelBuffer = BufferUtils.createByteBuffer(readbackRegion[2] * readbackRegion[3] * 4);
         GL11C.glReadPixels(readbackRegion[0], readbackRegion[1], readbackRegion[2], readbackRegion[3], GL11C.GL_RGBA, GL11C.GL_UNSIGNED_BYTE, pixelBuffer);

         for (int pixelIndex = 0; pixelIndex < pixelCount; pixelIndex++) {
            int[] pixels = readbackPixels;
            byte red = pixelBuffer.get();
            byte green = pixelBuffer.get();
            byte blue = pixelBuffer.get();
            byte alpha = pixelBuffer.get();
            pixels[pixelIndex] = ColorUtils.getColor(red, green, blue, alpha);
         }

         readbackRegion = null;
      }
   }

   @Override
   public void drawRect(long context, float x, float y, float width, float height, int argb) {
      NanoVG.nvgBeginPath(context);
      NanoVG.nvgRect(context, x, y, width, height);
      NVGColor nvgColor = this.color(context, argb);
      NanoVG.nvgFill(context);
      nvgColor.free();
   }

   @Override
   public void fillRectD(long context, double x, double y, double width, double height, int argb) {
      this.drawRect(context, (float)x, (float)y, (float)width, (float)height, argb);
   }

   @Override
   public void drawRoundedRect(long context, float x, float y, float width, float height, int argb, float radius) {
      NanoVG.nvgBeginPath(context);
      NanoVG.nvgRoundedRect(context, x, y, width, height, radius);
      NVGColor nvgColor = this.color(context, argb);
      NanoVG.nvgFill(context);
      nvgColor.free();
   }

   @Override
   public void fillRoundedRect(long context, float x, float y, float width, float height, int argb, float radius) {
      this.fillRoundedRectVarying(context, x, y, width, height, radius, radius, radius, radius, argb);
   }

   @Override
   public void drawRoundedRectVaried(long context, float x, float y, float width, float height, int argb, float topLeftRadius, float topRightRadius, float bottomRightRadius, float bottomLeftRadius) {
      NanoVG.nvgBeginPath(context);
      NanoVG.nvgRoundedRectVarying(context, x, y, width, height, topLeftRadius, topRightRadius, bottomRightRadius, bottomLeftRadius);
      NVGColor nvgColor = this.color(context, argb);
      NanoVG.nvgFill(context);
      nvgColor.free();
   }

   @Override
   public void fillRoundedRectVarying(long context, float x, float y, float width, float height, float topLeftRadius, float topRightRadius, float bottomRightRadius, float bottomLeftRadius, int argb) {
      try (NVGColor nvgColor = NanoVGHelper.INSTANCE.color(context, argb)) {
         float curveControlFactor = 0.625F;
         float radiusScale = 1.25F;
         NanoVG.nvgBeginPath(context);
         float maxRadius = Math.min(width, height) / (2.0F * radiusScale);
         float clampedTopLeftRadius = Math.min(topLeftRadius, maxRadius);
         float clampedTopRightRadius = Math.min(topRightRadius, maxRadius);
         float clampedBottomRightRadius = Math.min(bottomRightRadius, maxRadius);
         float clampedBottomLeftRadius = Math.min(bottomLeftRadius, maxRadius);
         if (clampedTopLeftRadius > 0.0F) {
            float scaledTopLeftRadius = clampedTopLeftRadius * radiusScale;
            NanoVG.nvgMoveTo(context, x, y + scaledTopLeftRadius);
            NanoVG.nvgBezierTo(context, x, y + scaledTopLeftRadius * (1.0F - curveControlFactor), x + scaledTopLeftRadius * (1.0F - curveControlFactor), y, x + scaledTopLeftRadius, y);
         } else {
            NanoVG.nvgMoveTo(context, x, y);
         }

         if (clampedTopRightRadius > 0.0F) {
            float scaledTopRightRadius = clampedTopRightRadius * radiusScale;
            NanoVG.nvgLineTo(context, x + width - scaledTopRightRadius, y);
            NanoVG.nvgBezierTo(context, x + width - scaledTopRightRadius * (1.0F - curveControlFactor), y, x + width, y + scaledTopRightRadius * (1.0F - curveControlFactor), x + width, y + scaledTopRightRadius);
         } else {
            NanoVG.nvgLineTo(context, x + width, y);
         }

         if (clampedBottomRightRadius > 0.0F) {
            float scaledBottomRightRadius = clampedBottomRightRadius * radiusScale;
            NanoVG.nvgLineTo(context, x + width, y + height - scaledBottomRightRadius);
            NanoVG.nvgBezierTo(
               context, x + width, y + height - scaledBottomRightRadius * (1.0F - curveControlFactor), x + width - scaledBottomRightRadius * (1.0F - curveControlFactor), y + height, x + width - scaledBottomRightRadius, y + height
            );
         } else {
            NanoVG.nvgLineTo(context, x + width, y + height);
         }

         if (clampedBottomLeftRadius > 0.0F) {
            float scaledBottomLeftRadius = clampedBottomLeftRadius * radiusScale;
            NanoVG.nvgLineTo(context, x + scaledBottomLeftRadius, y + height);
            NanoVG.nvgBezierTo(context, x + scaledBottomLeftRadius * (1.0F - curveControlFactor), y + height, x, y + height - scaledBottomLeftRadius * (1.0F - curveControlFactor), x, y + height - scaledBottomLeftRadius);
         } else {
            NanoVG.nvgLineTo(context, x, y + height);
         }

         NanoVG.nvgClosePath(context);
         NanoVG.nvgFillColor(context, nvgColor);
         NanoVG.nvgFill(context);
      }
   }

   @Override
   public void drawHollowRoundRect(long context, float x, float y, float width, float height, int argb, float radius, float strokeInset) {
      NanoVG.nvgBeginPath(context);
      NanoVG.nvgRoundedRect(context, x + strokeInset, y + strokeInset, width - strokeInset, height - strokeInset, radius);
      NanoVG.nvgStrokeWidth(context, strokeInset + 0.5F);
      NanoVG.nvgPathWinding(context, NanoVG.NVG_HOLE);
      NVGColor nvgColor = this.color(context, argb);
      NanoVG.nvgStrokeColor(context, nvgColor);
      NanoVG.nvgStroke(context);
      nvgColor.free();
   }

   @Override
   public void drawRectOutlineD(long context, double x, double y, double width, double height, double borderThickness, int argb) {
      this.fillRectBoundsD(context, x, y, x + width, y + borderThickness, argb);
      this.fillRectBoundsD(context, x, y, x + borderThickness, y + height, argb);
      this.fillRectBoundsD(context, x, y + height - borderThickness, x + width, y + height, argb);
      this.fillRectBoundsD(context, x + width - borderThickness, y, x + width, y + height, argb);
   }

   @Override
   public void drawRectOutline(long context, float x, float y, float width, float height, float borderThickness, int argb) {
      this.fillRectBoundsD(context, (double)x, (double)y, (double)(x + width), (double)(y + borderThickness), argb);
      this.fillRectBoundsD(context, (double)x, (double)y, (double)(x + borderThickness), (double)(y + height), argb);
      this.fillRectBoundsD(context, (double)x, (double)(y + height - borderThickness), (double)(x + width), (double)(y + height), argb);
      this.fillRectBoundsD(context, (double)(x + width - borderThickness), (double)y, (double)(x + width), (double)(y + height), argb);
   }

   @Override
   public void drawGradientRect(long context, float x, float y, float width, float height, int startArgb, int endArgb, NanoVGHelper.GradientDirection gradientDirection) {
      NVGPaint nvgPaint = NVGPaint.create();
      NanoVG.nvgBeginPath(context);
      NanoVG.nvgRect(context, x, y, width, height);
      NVGColor startColor = this.color(context, startArgb);
      NVGColor endColor = this.color(context, endArgb);
      float[] gradientLine = NanoVGHelper.GradientDirection.getValues(x, y, width, height, gradientDirection);
      NanoVG.nvgFillPaint(context, NanoVG.nvgLinearGradient(context, gradientLine[0], gradientLine[1], gradientLine[2], gradientLine[3], startColor, endColor, nvgPaint));
      NanoVG.nvgFillPaint(context, nvgPaint);
      NanoVG.nvgFill(context);
      startColor.free();
      endColor.free();
   }

   @Override
   public void drawGradientRoundedRect(
      long context, float x, float y, float width, float height, int startArgb, int endArgb, float radius, NanoVGHelper.GradientDirection gradientDirection
   ) {
      NVGPaint nvgPaint = NVGPaint.create();
      NanoVG.nvgBeginPath(context);
      NanoVG.nvgRoundedRect(context, x, y, width, height, radius);
      NVGColor startColor = this.color(context, startArgb);
      NVGColor endColor = this.color(context, endArgb);
      float[] gradientLine = NanoVGHelper.GradientDirection.getValues(x, y, width, height, gradientDirection);
      NanoVG.nvgFillPaint(context, NanoVG.nvgLinearGradient(context, gradientLine[0], gradientLine[1], gradientLine[2], gradientLine[3], startColor, endColor, nvgPaint));
      NanoVG.nvgFill(context);
      startColor.free();
      endColor.free();
   }

   @Override
   public void drawHSBBox(long context, float x, float y, float width, float height, int argb) {
      this.drawRoundedRect(context, x, y, width, height, argb, 8.0F);
      NVGPaint nvgPaint = NVGPaint.create();
      NanoVG.nvgBeginPath(context);
      NanoVG.nvgRoundedRect(context, x, y, width, height, 8.0F);
      NVGColor nvgColor = this.color(context, -1);
      NVGColor nvgColor2 = this.color(context, 0);
      NanoVG.nvgFillPaint(context, NanoVG.nvgLinearGradient(context, x, y, x + width, y, nvgColor, nvgColor2, nvgPaint));
      NanoVG.nvgFill(context);
      nvgColor.free();
      nvgColor2.free();
      NVGPaint nvgPaint2 = NVGPaint.create();
      NanoVG.nvgBeginPath(context);
      NanoVG.nvgRoundedRect(context, x, y, width, height, 8.0F);
      NVGColor nvgColor3 = this.color(context, 0);
      NVGColor nvgColor4 = this.color(context, -16777216);
      NanoVG.nvgFillPaint(context, NanoVG.nvgLinearGradient(context, x, y, x, y + height, nvgColor3, nvgColor4, nvgPaint2));
      NanoVG.nvgFill(context);
      nvgColor3.free();
      nvgColor4.free();
   }

   @Override
   public void drawCircle(long context, float centerX, float centerY, float radius, int argb) {
      NanoVG.nvgBeginPath(context);
      NanoVG.nvgCircle(context, centerX, centerY, radius);
      NVGColor nvgColor = this.color(context, argb);
      NanoVG.nvgFill(context);
      nvgColor.free();
   }

   @Override
   public void drawEllipse(long context, float centerX, float centerY, float radiusX, float radiusY, int argb) {
      NanoVG.nvgBeginPath(context);
      NanoVG.nvgEllipse(context, centerX, centerY, radiusX, radiusY);
      NVGColor nvgColor = this.color(context, argb);
      NanoVG.nvgFill(context);
      nvgColor.free();
   }

   @Override
   public void drawHollowEllipse(long context, float centerX, float centerY, float radiusX, float radiusY, int argb, float baseStrokeWidth) {
      NanoVG.nvgBeginPath(context);
      NanoVG.nvgEllipse(context, centerX, centerY, radiusX, radiusY);
      NanoVG.nvgStrokeWidth(context, baseStrokeWidth + 0.5F);
      NanoVG.nvgPathWinding(context, NanoVG.NVG_HOLE);
      NVGColor nvgColor = this.color(context, argb);
      NanoVG.nvgStrokeColor(context, nvgColor);
      NanoVG.nvgStroke(context);
      nvgColor.free();
   }

   @Override
   public void drawArcStroke(long context, float centerX, float centerY, float radius, float startAngleRadians, float endAngleRadians, float baseStrokeWidth) {
      NanoVG.nvgBeginPath(context);
      NanoVG.nvgArc(context, centerX, centerY, radius, startAngleRadians, endAngleRadians, NanoVG.NVG_CW);
      NanoVG.nvgStrokeWidth(context, baseStrokeWidth + 0.5F);
      NVGColor nvgColor = this.color(context, -1);
      NanoVG.nvgStrokeColor(context, nvgColor);
      NanoVG.nvgStroke(context);
      nvgColor.free();
   }

   @Override
   public void drawTextWithFormatting(long vg, String text, float x, float y, int color, float size, Font font) {
      drawFormattedRuns(vg, text, x, y, color, size, font, NanoVG.NVG_ALIGN_MIDDLE);
   }

   @Override
   public void drawRawTextWithFormatting(long vg, String text, float x, float y, int color, float size, Font font) {
      drawFormattedRuns(vg, text, x, y, color, size, font, NanoVG.NVG_ALIGN_TOP);
   }

   private void drawFormattedRuns(long vg, String text, float x, float y, int color, float size, Font font, int align) {
      if (text.isEmpty()) return;
      NanoVG.nvgFontSize(vg, size);
      NanoVG.nvgFontFace(vg, font.getName());
      NanoVG.nvgTextAlign(vg, NanoVG.NVG_ALIGN_LEFT | align);
      try (var stack = MemoryStack.stackPush()) {
         NVGColor paint = NVGColor.malloc(stack);
         int start = 0, current = color;
         for (int i = text.indexOf('§'); i >= 0 && i + 1 < text.length(); i = text.indexOf('§', i + 1)) {
            int code = "0123456789abcdefklmnor".indexOf(text.charAt(i + 1));
            if (code < 0) continue;
            if (start < i) x = drawRun(vg, text.substring(start, i), x, y, current, paint);
            if (code < 16) current = dev.southside.utils.color.ColorUtil.withAlphaInt(ColorCodes.colorCode[code], 255);
            else if (code == 21) current = color;
            i++;
            start = i + 1;
         }
         if (start < text.length()) drawRun(vg, start == 0 ? text : text.substring(start), x, y, current, paint);
      }
   }

   private static float drawRun(long vg, String text, float x, float y, int color, NVGColor paint) {
      NanoVG.nvgRGBA((byte)(color >> 16), (byte)(color >> 8), (byte)color, (byte)(color >>> 24), paint);
      NanoVG.nvgFillColor(vg, paint);
      return NanoVG.nvgText(vg, x, y, text); // Absolute pen position of the next run.
   }

   @Override
   public void drawRawText(long context, String text, float x, float y, int argb, float fontSize, Font font) {
      NanoVG.nvgBeginPath(context);
      NanoVG.nvgFontSize(context, fontSize);
      NanoVG.nvgFontFace(context, font.getName());
      NanoVG.nvgTextAlign(context, NanoVG.NVG_ALIGN_LEFT | NanoVG.NVG_ALIGN_TOP);
      NVGColor nvgColor = this.color(context, argb);
      NanoVG.nvgText(context, x, y, text);
      nvgColor.free();
   }

   @Override
   public void drawEllipsizedText(long context, String text, float x, float y, float maxWidth, int argb, float fontSize, Font font) {
      if (text == null || text.isEmpty() || maxWidth <= 0f) return;
      String fitted = text;
      if (getTextWidth(context, fitted, fontSize, font) > maxWidth) {
         while (!fitted.isEmpty() && getTextWidth(context, fitted + "...", fontSize, font) > maxWidth) {
            fitted = fitted.substring(0, fitted.offsetByCodePoints(fitted.length(), -1));
         }
         fitted += "...";
      }
      drawText(context, fitted, x, y, argb, fontSize, font);
   }

   @Override
   public void drawSpinner(long context, float x, float y, float radius, float stroke) {
      float start = (System.nanoTime() % 1_000_000_000L) / 1_000_000_000f * 6.2832f;
      drawArcStroke(context, x, y, radius, start, start + 4.7124f, stroke);
   }

   @Override
   public void drawText(long context, String text, float x, float y, int argb, float fontSize, Font font) {
      NanoVG.nvgBeginPath(context);
      NanoVG.nvgFontSize(context, fontSize);
      NanoVG.nvgFontFace(context, font.getName());
      NanoVG.nvgTextAlign(context, NanoVG.NVG_ALIGN_LEFT | NanoVG.NVG_ALIGN_MIDDLE);
      NVGColor nvgColor = this.color(context, argb);
      NanoVG.nvgText(context, x, y, text);
      nvgColor.free();
   }

   @Override
   public void drawCenteredText(long context, String text, float x, float y, int argb, float fontSize, Font font) {
      NanoVG.nvgBeginPath(context);
      NanoVG.nvgFontSize(context, fontSize);
      NanoVG.nvgFontFace(context, font.getName());
      NanoVG.nvgTextAlign(context, NanoVG.NVG_ALIGN_CENTER | NanoVG.NVG_ALIGN_MIDDLE);
      NVGColor nvgColor = this.color(context, argb);
      NanoVG.nvgText(context, x, y, text);
      nvgColor.free();
   }

   @Override
   public void drawWrappedString(long context, String text, float x, float y, float wrapWidth, int argb, float fontSize, Font font) {
      NanoVG.nvgBeginPath(context);
      NanoVG.nvgFontSize(context, fontSize);
      NanoVG.nvgFontFace(context, font.getName());
      NanoVG.nvgTextAlign(context, NanoVG.NVG_ALIGN_LEFT | NanoVG.NVG_ALIGN_MIDDLE);
      NVGColor nvgColor = this.color(context, argb);
      NanoVG.nvgTextBox(context, x, y, wrapWidth, text);
      nvgColor.free();
   }

   @Override
   public void drawWrappedString(long context, String text, float x, float y, float wrapWidth, int argb, float fontSize, float lineHeightMultiplier, Font font) {
      NanoVG.nvgBeginPath(context);
      NanoVG.nvgFontSize(context, fontSize);
      NanoVG.nvgFontFace(context, font.getName());
      NanoVG.nvgTextLineHeight(context, lineHeightMultiplier);
      NanoVG.nvgTextAlign(context, NanoVG.NVG_ALIGN_LEFT | NanoVG.NVG_ALIGN_MIDDLE);
      NVGColor nvgColor = this.color(context, argb);
      NanoVG.nvgTextBox(context, x, y, wrapWidth, text);
      nvgColor.free();
   }

   @Override
   public float[] getWrappedStringBounds(long context, String text, float wrapWidth, float fontSize, Font font) {
      float[] bounds = new float[4];
      NanoVG.nvgFontSize(context, fontSize);
      NanoVG.nvgFontFace(context, font.getName());
      NanoVG.nvgTextBoxBounds(context, 0.0F, 0.0F, wrapWidth, text, bounds);
      return bounds;
   }

   @Override
   public float[] getWrappedStringBounds(long context, String text, float wrapWidth, float fontSize, float lineHeightMultiplier, Font font) {
      float[] bounds = new float[4];
      NanoVG.nvgFontSize(context, fontSize);
      NanoVG.nvgFontFace(context, font.getName());
      NanoVG.nvgTextLineHeight(context, lineHeightMultiplier);
      NanoVG.nvgTextBoxBounds(context, 0.0F, 0.0F, wrapWidth, text, bounds);
      return bounds;
   }

   @Override
   public float getWrappedStringHeight(long context, String text, float wrapWidth, float fontSize, float lineHeightMultiplier, Font font) {
      float[] bounds = new float[4];
      NanoVG.nvgFontSize(context, fontSize);
      NanoVG.nvgFontFace(context, font.getName());
      NanoVG.nvgTextLineHeight(context, lineHeightMultiplier);
      NanoVG.nvgTextBoxBounds(context, 0.0F, 0.0F, wrapWidth, text, bounds);
      return bounds[3] - bounds[1];
   }

   @Override
   public float getWrappedStringWidth(long context, String text, float wrapWidth, float fontSize, Font font) {
      float[] bounds = new float[4];
      NanoVG.nvgFontSize(context, fontSize);
      NanoVG.nvgFontFace(context, font.getName());
      NanoVG.nvgTextBoxBounds(context, 0.0F, 0.0F, wrapWidth, text, bounds);
      return bounds[2] - bounds[0];
   }

   @Override
   public float getWrappedStringWidth(long context, String text, float wrapWidth, float fontSize, float lineHeightMultiplier, Font font) {
      float[] bounds = new float[4];
      NanoVG.nvgFontSize(context, fontSize);
      NanoVG.nvgFontFace(context, font.getName());
      NanoVG.nvgTextLineHeight(context, lineHeightMultiplier);
      NanoVG.nvgTextBoxBounds(context, 0.0F, 0.0F, wrapWidth, text, bounds);
      return bounds[2] - bounds[0];
   }

   @Override
   public void renderEasterEggWatermark(long context, float x, float y, float fontSize, Font font, InputHandler inputHandler) {
      String text = "https://www.youtube.com/watch?v=dQw4w9WgXcQ";
      this.drawText(context, text, x, y, -15112193, fontSize, font);
      float textWidth = this.getTextWidth(context, text, fontSize, font);
      this.drawRect(context, x, y + fontSize / 2.0F, textWidth, 1.0F, -15112193);
      float hitX = (int)(x - 2.0F);
      float hitY = (int)(y - 1.0F);
      float hitWidth = (int)(textWidth + 4.0F);
      float hitHeight = (int)(fontSize / 2.0F + 3.0F);
      if (inputHandler.isAreaClicked(hitX, hitY, hitWidth, hitHeight)) {
         NetworkUtils.browseLink("https://www.youtube.com/watch?v=dQw4w9WgXcQ");
      }
   }

   @Deprecated
   @Override
   public void drawImage(long context, String resourcePath, float x, float y, float width, float height) {
      this.drawImage(context, resourcePath, x, y, width, height, IOUtils.class);
   }

   @Override
   public void drawImage(long context, String resourcePath, float x, float y, float width, float height, Class<?> resourceClass) {
      AssetHelper textureCache = AssetHelper.INSTANCE;
      if (textureCache.loadImage(context, resourcePath, resourceClass)) {
         NVGPaint imagePaint = NVGPaint.calloc();
         int imageId = textureCache.getImage(resourcePath);
         NanoVG.nvgBeginPath(context);
         NanoVG.nvgImagePattern(context, x, y, width, height, 0.0F, imageId, 1.0F, imagePaint);
         NanoVG.nvgRect(context, x, y, width, height);
         NanoVG.nvgFillPaint(context, imagePaint);
         NanoVG.nvgFill(context);
         imagePaint.free();
      }
   }

   @Override
   public void drawImage(long context, String resourcePath, float x, float y, float width, float height, int argb, Class<?> resourceClass) {
      AssetHelper textureCache = AssetHelper.INSTANCE;
      if (textureCache.loadImage(context, resourcePath, resourceClass)) {
         NVGPaint imagePaint = NVGPaint.calloc();
         int imageId = textureCache.getImage(resourcePath);
         NanoVG.nvgBeginPath(context);
         NanoVG.nvgImagePattern(context, x, y, width, height, 0.0F, imageId, 1.0F, imagePaint);
         this.drawImageCommon(context, x, y, width, height, argb, imagePaint);
         imagePaint.free();
      }
   }

   private void drawImageCommon(long context, float x, float y, float width, float height, int argb, NVGPaint nvgPaint) {
      NanoVG.nvgRGBA((byte)(argb >> 16 & 0xFF), (byte)(argb >> 8 & 0xFF), (byte)(argb & 0xFF), (byte)(argb >> 24 & 0xFF), nvgPaint.innerColor());
      NanoVG.nvgRect(context, x, y, width, height);
      NanoVG.nvgFillPaint(context, nvgPaint);
      NanoVG.nvgFill(context);
   }

   @Override
   public void drawImage(long context, Image image, float x, float y, float width, float height) {
      AssetHelper textureCache = AssetHelper.INSTANCE;
      if (textureCache.loadImage(context, image)) {
         this.drawImage(context, image.filePath, x, y, width, height, image.getClass());
      }
   }

   @Override
   public void drawImage(long context, Image image, float x, float y, float width, float height, int argb) {
      AssetHelper textureCache = AssetHelper.INSTANCE;
      if (textureCache.loadImage(context, image)) {
         this.drawImage(context, image.filePath, x, y, width, height, argb, image.getClass());
      }
   }

   @Deprecated
   @Override
   public void drawRoundImage(long context, String resourcePath, float x, float y, float width, float height, float radius) {
      this.drawRoundImage(context, resourcePath, x, y, width, height, radius, IOUtils.class);
   }

   @Override
   public void drawRoundImage(long context, String resourcePath, float x, float y, float width, float height, float radius, Class<?> resourceClass) {
      AssetHelper textureCache = AssetHelper.INSTANCE;
      if (textureCache.loadImage(context, resourcePath, resourceClass)) {
         NVGPaint imagePaint = NVGPaint.calloc();
         int imageId = textureCache.getImage(resourcePath);
         NanoVG.nvgBeginPath(context);
         NanoVG.nvgImagePattern(context, x, y, width, height, 0.0F, imageId, 1.0F, imagePaint);
         NanoVG.nvgRoundedRect(context, x, y, width, height, radius);
         NanoVG.nvgFillPaint(context, imagePaint);
         NanoVG.nvgFill(context);
         imagePaint.free();
      }
   }

   @Deprecated
   @Override
   public void drawRoundImage(long context, Image image, float x, float y, float width, float height, float radius) {
      if (AssetHelper.INSTANCE.loadImage(context, image)) {
         this.drawRoundImage(context, image.filePath, x, y, width, height, radius, image.getClass());
      }
   }

   @Override
   public float getTextWidth(long context, String text, float fontSize, Font font) {
      int code = text.indexOf('§');
      if (code >= 0 && code + 1 < text.length()) {
         StringBuilder plain = new StringBuilder(text.length());
         int start = 0;
         while (code >= 0 && code + 1 < text.length()) {
            plain.append(text, start, code);
            start = code + 2;
            code = text.indexOf('§', start);
         }
         text = plain.append(text, start, text.length()).toString();
      }
      NanoVG.nvgFontSize(context, fontSize);
      NanoVG.nvgFontFace(context, font.getName());
      return NanoVG.nvgTextBounds(context, 0.0F, 0.0F, text, (float[]) null);
   }

   @Override
   public float getTextHeight(long context, float fontSize, Font font) {
      NanoVG.nvgFontSize(context, fontSize);
      float[] ascender = new float[1];
      float[] descender = new float[1];
      float[] lineHeight = new float[1];
      NanoVG.nvgFontFace(context, font.getName());
      NanoVG.nvgTextMetrics(context, ascender, descender, lineHeight);
      return lineHeight[0];
   }

   @Override
   public void drawLine(long context, float startX, float startY, float endX, float endY, float strokeWidth, int argb) {
      NanoVG.nvgBeginPath(context);
      NanoVG.nvgMoveTo(context, startX, startY);
      NanoVG.nvgLineTo(context, endX, endY);
      NVGColor nvgColor = this.color(context, argb);
      NanoVG.nvgStrokeColor(context, nvgColor);
      NanoVG.nvgStrokeWidth(context, strokeWidth);
      NanoVG.nvgStroke(context);
      nvgColor.free();
   }

   @Override
   public void fillRectBoundsD(long context, double x1, double y1, double x2, double y2, int argb) {
      this.fillRectD(context, (double)((float)x1), (double)((float)y1), (double)((float)x2) - x1, (double)((float)y2) - y1, argb);
   }

   @Override
   public void drawDropShadow(long context, float x, float y, float width, float height, float blur, float spread, float radius) {
      this.drawDropShadow(context, x, y, width, height, blur, spread, radius, new Color(0, 0, 0, 127));
   }

   @Override
   public void drawDropShadow(long context, float x, float y, float width, float height, float blur, float spread, float radius, Color color) {
      try (
         NVGPaint shadowPaint = NVGPaint.calloc();
         NVGColor innerColor = NVGColor.calloc();
         NVGColor outerColor = NVGColor.calloc();
      ) {
         this.fillNVGColorWithRGBA(
            (float)color.getRed() / 255.0F, (float)color.getGreen() / 255.0F, (float)color.getBlue() / 255.0F, (float)color.getAlpha() / 255.0F, innerColor
         );
         this.fillNVGColorWithRGBA((float)color.getRed() / 255.0F, (float)color.getGreen() / 255.0F, (float)color.getBlue() / 255.0F, 0.0F, outerColor);
         NanoVG.nvgBoxGradient(context, x - spread, y - spread, width + 2.0F * spread, height + 2.0F * spread, radius + spread, blur, innerColor, outerColor, shadowPaint);
         NanoVG.nvgBeginPath(context);
         NanoVG.nvgRoundedRect(context, x - spread - blur, y - spread - blur, width + 2.0F * spread + 2.0F * blur, height + 2.0F * spread + 2.0F * blur, radius + spread);
         NanoVG.nvgRoundedRect(context, x, y, width, height, radius);
         NanoVG.nvgPathWinding(context, NanoVG.NVG_HOLE);
         NanoVG.nvgFillPaint(context, shadowPaint);
         NanoVG.nvgFill(context);
      }
   }

   @Override
   public void fillNVGColorWithRGBA(float red, float green, float blue, float alpha, NVGColor nvgColor) {
      nvgColor.r(red);
      nvgColor.g(green);
      nvgColor.b(blue);
      nvgColor.a(alpha);
   }

   @Override
   public NVGColor color(long context, int argb) {
      NVGColor nvgColor = NVGColor.calloc();
      NanoVG.nvgRGBA((byte)(argb >> 16 & 0xFF), (byte)(argb >> 8 & 0xFF), (byte)(argb & 0xFF), (byte)(argb >> 24 & 0xFF), nvgColor);
      NanoVG.nvgFillColor(context, nvgColor);
      return nvgColor;
   }

   @Override
   public void scale(long context, float scaleX, float scaleY) {
      NanoVG.nvgScale(context, scaleX, scaleY);
   }

   @Override
   public void translate(long context, float offsetX, float offsetY) {
      NanoVG.nvgTranslate(context, offsetX, offsetY);
   }

   @Override
   public void rotate(long context, double angleDegrees) {
      NanoVG.nvgRotate(context, (float)Math.toRadians(angleDegrees));
   }

   @Override
   public void resetTransform(long context) {
      NanoVG.nvgResetTransform(context);
   }

   @Override
   public void saveState(long context) {
      NanoVG.nvgSave(context);
   }

   @Override
   public void restoreState(long context) {
      NanoVG.nvgRestore(context);
   }

   @Override
   public void setAlpha(long context, float requestedAlpha) {
      float effectiveAlpha = requestedAlpha;
      if (OneConfigGui.INSTANCE != null && OneConfigGui.INSTANCE.isDrawing() && requestedAlpha > OneConfigGui.INSTANCE.transparencyFactor) {
         effectiveAlpha = OneConfigGui.INSTANCE.transparencyFactor;
      }

      this.globalAlpha = effectiveAlpha;
      NanoVG.nvgGlobalAlpha(context, effectiveAlpha);
   }

   @Override
   public float getGlobalAlpha() {
      return this.globalAlpha;
   }

   @Deprecated
   @Override
   public void drawSvg(long context, String resourcePath, float x, float y, float width, float height, float scale) {
      this.drawSvg(context, resourcePath, x, y, width, height, scale, IOUtils.class);
   }

   @Override
   public void drawSvg(long context, String resourcePath, float x, float y, float width, float height, float scale, Class<?> resourceClass) {
      float rasterWidth = width * scale;
      float rasterHeight = height * scale;
      AssetHelper textureCache = AssetHelper.INSTANCE;
      if (textureCache.loadSVG(context, resourcePath, rasterWidth, rasterHeight, resourceClass)) {
         NVGPaint nvgPaint = NVGPaint.calloc();
         int svgTextureId = textureCache.getSVG(resourcePath, rasterWidth, rasterHeight);
         NanoVG.nvgBeginPath(context);
         NanoVG.nvgImagePattern(context, x, y, width, height, 0.0F, svgTextureId, 1.0F, nvgPaint);
         NanoVG.nvgRect(context, x, y, width, height);
         NanoVG.nvgFillPaint(context, nvgPaint);
         NanoVG.nvgFill(context);
         nvgPaint.free();
      }
   }

   @Deprecated
   @Override
   public void drawSvg(long context, String resourcePath, float x, float y, float width, float height) {
      this.drawSvg(context, resourcePath, x, y, width, height, IOUtils.class);
   }

   @Override
   public void drawSvg(long context, String resourcePath, float x, float y, float width, float height, Class<?> resourceClass) {
      if (OneConfigGui.isOpen()) {
         this.drawSvg(context, resourcePath, x, y, width, height, OneConfigGui.getScaleFactor(), resourceClass);
      } else {
         this.drawSvg(context, resourcePath, x, y, width, height, 1.0F, resourceClass);
      }
   }

   @Override
   public void drawSvg(long context, String resourcePath, float x, float y, float width, float height, int argb, float scale) {
      this.drawSvg(context, resourcePath, x, y, width, height, argb, scale, IOUtils.class);
   }

   @Override
   public void drawSvg(long context, String resourcePath, float x, float y, float width, float height, int argb, float scale, Class<?> resourceClass) {
      float rasterWidth = width * scale;
      float rasterHeight = height * scale;
      AssetHelper textureCache = AssetHelper.INSTANCE;
      if (textureCache.loadSVG(context, resourcePath, rasterWidth, rasterHeight, resourceClass)) {
         NVGPaint nvgPaint = NVGPaint.calloc();
         int svgTextureId = textureCache.getSVG(resourcePath, rasterWidth, rasterHeight);
         NanoVG.nvgBeginPath(context);
         NanoVG.nvgImagePattern(context, x, y, width, height, 0.0F, svgTextureId, 1.0F, nvgPaint);
         this.drawImageCommon(context, x, y, width, height, argb, nvgPaint);
         nvgPaint.free();
      }
   }

   @Override
   public void drawSvg(long context, String resourcePath, float x, float y, float width, float height, int argb) {
      this.drawSvg(context, resourcePath, x, y, width, height, argb, IOUtils.class);
   }

   @Override
   public void drawSvg(long context, String resourcePath, float x, float y, float width, float height, int argb, Class<?> resourceClass) {
      if (OneConfigGui.isOpen()) {
         this.drawSvg(context, resourcePath, x, y, width, height, argb, OneConfigGui.getScaleFactor(), resourceClass);
      } else {
         this.drawSvg(context, resourcePath, x, y, width, height, argb, 1.0F, resourceClass);
      }
   }

   @Override
   public void drawSvg(long context, SVG svgIcon, float x, float y, float width, float height, float scale) {
      this.drawSvg(context, svgIcon.filePath, x, y, width, height, scale, svgIcon.getClass());
   }

   @Override
   public void drawSvg(long context, SVG svgIcon, float x, float y, float width, float height) {
      this.drawSvg(context, svgIcon.filePath, x, y, width, height, svgIcon.getClass());
   }

   @Override
   public void drawSvg(long context, SVG svgIcon, float x, float y, float width, float height, int argb, float scale) {
      this.drawSvg(context, svgIcon.filePath, x, y, width, height, argb, scale, svgIcon.getClass());
   }

   @Override
   public void drawSvg(long context, SVG svgIcon, float x, float y, float width, float height, int argb) {
      if (OneConfigGui.isOpen()) {
         this.drawSvg(context, svgIcon, x, y, width, height, argb, OneConfigGui.getScaleFactor());
      } else {
         this.drawSvg(context, svgIcon, x, y, width, height, argb, 1.0F);
      }
   }

   @Override
   public void drawInfo(long context, InfoType noticeType, float x, float y, float size) {
      SVG svgIcon = null;
      int outerColor = 0;
      int innerColor = 0;
      switch (noticeType) {
         case INFO:
            svgIcon = SVGs.INFO_CIRCLE;
            outerColor = Colors.GRAY_400;
            innerColor = Colors.GRAY_300;
            break;
         case SUCCESS:
            svgIcon = SVGs.CHECK_CIRCLE;
            outerColor = Colors.SUCCESS_700;
            innerColor = Colors.SUCCESS_600;
            break;
         case WARNING:
            svgIcon = SVGs.WARNING;
            outerColor = Colors.WARNING_600;
            innerColor = Colors.WARNING_500;
            break;
         case ERROR:
            svgIcon = SVGs.ERROR;
            outerColor = Colors.ERROR_700;
            innerColor = Colors.ERROR_600;
      }

      float centerX = x + size / 2.0F;
      float centerY = y + size / 2.0F;
      this.drawCircle(context, centerX, centerY, size / 2.0F, outerColor);
      this.drawCircle(context, centerX, centerY, size / 2.0F - size / 12.0F, innerColor);
      float iconSize = size / 1.75F;
      this.drawSvg(context, svgIcon, centerX - iconSize / 2.0F, centerY - iconSize / 2.0F, iconSize, iconSize);
   }

   @Override
   public int[] readPixels(int x, int y, int width, int height) {
      readbackRegion = new int[]{x, y, width, height};
      int[] pixels = readbackPixels;
      readbackPixels = new int[]{0};
      return pixels;
   }

   @Override
   public boolean isDrawing() {
      return this.nvgFrameActive;
   }

   @Deprecated
   @Override
   public int drawBorderedText(String text, float x, float y, int color, int opacity) {
      return TextRenderer.drawBorderedText(text, x, y, color, opacity);
   }

   @Deprecated
   @Override
   public void drawScaledString(String text, float x, float y, int color, NanoVGHelper.TextType shadowMode, float scale) {
      TextRenderer.drawScaledString(text, x, y, color, TextRenderer.TextType.toType(shadowMode.ordinal()), scale);
   }

   public class RenderFrameStateListener {
      RenderFrameStateListener() {
      }

      @EventHandler
      public void onFramebufferRender(FramebufferRenderEvent event) {
         if (event.phase == Stage.POST && NanoVGHelperImpl.this.nvgFrameActive) {
            if (NanoVGHelperImpl.this.framePendingClose) {
               NanoVGHelperImpl.this.nvgFrameActive = false;
               NanoVGHelperImpl.this.framePendingClose = false;
            } else {
               NanoVGHelperImpl.this.framePendingClose = true;
            }
         }
      }
   }
}
