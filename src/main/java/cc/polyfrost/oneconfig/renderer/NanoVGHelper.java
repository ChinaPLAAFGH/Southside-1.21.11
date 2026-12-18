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

package cc.polyfrost.oneconfig.renderer;

import cc.polyfrost.oneconfig.config.data.InfoType;
import cc.polyfrost.oneconfig.renderer.asset.Image;
import cc.polyfrost.oneconfig.renderer.asset.SVG;
import cc.polyfrost.oneconfig.renderer.font.Font;
import cc.polyfrost.oneconfig.utils.InputHandler;
import java.awt.Color;
import java.util.function.LongConsumer;
import org.jetbrains.annotations.NotNull;
import org.lwjgl.nanovg.NVGColor;

public interface NanoVGHelper {
   // Default methods would initialize this interface while LwjglManager.INSTANCE is still being constructed.
   NanoVGHelper INSTANCE = LwjglManager.INSTANCE.getNanoVGHelper();

   void setupAndDraw(LongConsumer drawCallback);

   void setupAndDraw(boolean scaled, LongConsumer drawCallback);

   void setupAndDraw(float pixelRatio, LongConsumer drawCallback);

   void drawRect(long context, float x, float y, float width, float height, int argb);

   void fillRectD(long context, double x, double y, double width, double height, int argb);

   void drawRoundedRect(long context, float x, float y, float width, float height, int argb, float radius);

   void fillRoundedRect(long context, float x, float y, float width, float height, int argb, float radius);

   void drawRoundedRectVaried(long context, float x, float y, float width, float height, int argb, float topLeftRadius, float topRightRadius, float bottomRightRadius, float bottomLeftRadius);

   void fillRoundedRectVarying(long context, float x, float y, float width, float height, float topLeftRadius, float topRightRadius, float bottomRightRadius, float bottomLeftRadius, int argb);

   void drawHollowRoundRect(long context, float x, float y, float width, float height, int argb, float radius, float strokeInset);

   void drawRectOutlineD(long context, double x, double y, double width, double height, double borderThickness, int argb);

   void drawRectOutline(long context, float x, float y, float width, float height, float borderThickness, int argb);

   void drawGradientRect(long context, float x, float y, float width, float height, int startArgb, int endArgb, NanoVGHelper.GradientDirection gradientDirection);

   void drawGradientRoundedRect(
      long context, float x, float y, float width, float height, int startArgb, int endArgb, float radius, NanoVGHelper.GradientDirection gradientDirection
   );

   void drawHSBBox(long context, float x, float y, float width, float height, int argb);

   void drawCircle(long context, float centerX, float centerY, float radius, int argb);

   void drawEllipse(long context, float centerX, float centerY, float radiusX, float radiusY, int argb);

   void drawHollowEllipse(long context, float centerX, float centerY, float radiusX, float radiusY, int argb, float baseStrokeWidth);

   void drawArcStroke(long context, float centerX, float centerY, float radius, float startAngleRadians, float endAngleRadians, float baseStrokeWidth);

   void drawTextWithFormatting(long context, String text, float x, float y, int initialArgb, float fontSize, Font font);

   void drawRawText(long context, String text, float x, float y, int argb, float fontSize, Font font);

   void drawRawTextWithFormatting(long context, String text, float x, float y, int initialArgb, float fontSize, Font font);

   void drawText(long context, String text, float x, float y, int argb, float fontSize, Font font);

   void drawEllipsizedText(long context, String text, float x, float y, float maxWidth, int argb, float fontSize, Font font);

   void drawSpinner(long context, float x, float y, float radius, float stroke);

   void drawCenteredText(long context, String text, float x, float y, int argb, float fontSize, Font font);

   void drawWrappedString(long context, String text, float x, float y, float wrapWidth, int argb, float fontSize, Font font);

   void drawWrappedString(long context, String text, float x, float y, float wrapWidth, int argb, float fontSize, float lineHeightMultiplier, Font font);

   float[] getWrappedStringBounds(long context, String text, float wrapWidth, float fontSize, Font font);

   float[] getWrappedStringBounds(long context, String text, float wrapWidth, float fontSize, float lineHeightMultiplier, Font font);

   float getWrappedStringHeight(long context, String text, float wrapWidth, float fontSize, float lineHeightMultiplier, Font font);

   float getWrappedStringWidth(long context, String text, float wrapWidth, float fontSize, Font font);

   float getWrappedStringWidth(long context, String text, float wrapWidth, float fontSize, float lineHeightMultiplier, Font font);

   void renderEasterEggWatermark(long context, float x, float y, float fontSize, Font font, InputHandler inputHandler);

   @Deprecated
   void drawImage(long context, String resourcePath, float x, float y, float width, float height);

   void drawImage(long context, String resourcePath, float x, float y, float width, float height, Class<?> resourceClass);

   void drawImage(long context, String resourcePath, float x, float y, float width, float height, int argb, Class<?> resourceClass);

   void drawImage(long context, Image image, float x, float y, float width, float height);

   void drawImage(long context, Image image, float x, float y, float width, float height, int argb);

   @Deprecated
   void drawRoundImage(long context, String resourcePath, float x, float y, float width, float height, float radius);

   void drawRoundImage(long context, String resourcePath, float x, float y, float width, float height, float radius, Class<?> resourceClass);

   void drawRoundImage(long context, Image image, float x, float y, float width, float height, float radius);

   float getTextWidth(long context, String text, float fontSize, Font font);

   float getTextHeight(long context, float fontSize, Font font);

   void drawLine(long context, float startX, float startY, float endX, float endY, float strokeWidth, int argb);

   void fillRectBoundsD(long context, double x1, double y1, double x2, double y2, int argb);

   void drawDropShadow(long context, float x, float y, float width, float height, float blur, float spread, float radius);

   void drawDropShadow(long context, float x, float y, float width, float height, float blur, float spread, float radius, Color color);

   void fillNVGColorWithRGBA(float red, float green, float blue, float alpha, NVGColor nvgColor);

   NVGColor color(long context, int argb);

   void scale(long context, float scaleX, float scaleY);

   void resetTransform(long context);

   void saveState(long context);

   void restoreState(long context);

   void setAlpha(long context, float requestedAlpha);

   float getGlobalAlpha();

   @Deprecated
   void drawSvg(long context, String resourcePath, float x, float y, float width, float height, float scale);

   void drawSvg(long context, String resourcePath, float x, float y, float width, float height, float scale, Class<?> resourceClass);

   @Deprecated
   void drawSvg(long context, String resourcePath, float x, float y, float width, float height);

   void drawSvg(long context, String resourcePath, float x, float y, float width, float height, Class<?> resourceClass);

   @Deprecated
   void drawSvg(long context, String resourcePath, float x, float y, float width, float height, int argb, float scale);

   void drawSvg(long context, String resourcePath, float x, float y, float width, float height, int argb, float scale, Class<?> resourceClass);

   @Deprecated
   void drawSvg(long context, String resourcePath, float x, float y, float width, float height, int argb);

   void drawSvg(long context, String resourcePath, float x, float y, float width, float height, int argb, Class<?> resourceClass);

   void drawSvg(long context, SVG svgIcon, float x, float y, float width, float height, float scale);

   void drawSvg(long context, SVG svgIcon, float x, float y, float width, float height);

   void drawSvg(long context, SVG svgIcon, float x, float y, float width, float height, int argb, float scale);

   void drawSvg(long context, SVG svgIcon, float x, float y, float width, float height, int argb);

   void drawInfo(long context, InfoType type, float x, float y, float size);

   /**
    * Requests a pixel region and returns the result from the previous frame.
    * The read is performed after the NanoVG frame has ended.
    */
   int[] readPixels(int x, int y, int width, int height);

   boolean isDrawing();

   @Deprecated
   int drawBorderedText(String text, float x, float y, int color, int opacity);

   @Deprecated
   void drawScaledString(String text, float x, float y, int color, NanoVGHelper.TextType shadowMode, float scale);

   void translate(long context, float offsetX, float offsetY);

   void rotate(long context, double angleDegrees);

   public static enum GradientDirection {
      DOWN,
      UP,
      LEFT,
      RIGHT,
      DIAGONAL_DOWN,
      DIAGONAL_UP;

      public static float[] getValues(float x, float y, float width, float height, @NotNull NanoVGHelper.GradientDirection direction) {
         switch (direction) {
            case DOWN:
            default:
               return new float[]{x, y, x, y + height};
            case UP:
               return new float[]{x, y + height, x, y};
            case LEFT:
               return new float[]{x + width, y, x, y};
            case RIGHT:
               return new float[]{x, y, x + width, y};
            case DIAGONAL_DOWN:
               return new float[]{x, y, x + width, y + height};
            case DIAGONAL_UP:
               return new float[]{x, y + height, x + width, y};
         }
      }
   }

   public static enum TextType {
      NONE,
      SHADOW,
      FULL;

      public static TextType toType(int index) {
         return values()[index];
      }
   }
}
