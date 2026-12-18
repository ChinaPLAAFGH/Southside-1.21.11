package dev.southside.render.nanovg;

import dev.southside.utils.render.FontAssetLoader;
import java.awt.Color;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import org.lwjgl.nanovg.NVGColor;
import org.lwjgl.nanovg.NVGPaint;
import org.lwjgl.nanovg.NanoVG;
import org.lwjgl.system.MemoryUtil;

public class NanoVgFontRenderer {
   public final String fontKey;
   public int fontHandle;
   public float fontSize;

   public void drawTextTopLeft(String text, float x, float y, float textSize, Color color) {
      NanoVG.nvgTextAlign(NanoVgCleanup.nvgContextHandle, 9);
      NVGColor nativeColor = NVGColor.calloc();
      nativeColor.r((float)color.getRed() / 255.0F).g((float)color.getGreen() / 255.0F).b((float)color.getBlue() / 255.0F).a((float)color.getAlpha() / 255.0F);
      NanoVG.nvgFillColor(NanoVgCleanup.nvgContextHandle, nativeColor);
      nativeColor.free();
      this.drawTextRaw(text, x, y + 1.0F, textSize);
   }

   public void drawTextWithAlignment(String text, float x, float y, float textSize, float blurRadius, int alignment, Color color) {
      NanoVG.nvgTextAlign(NanoVgCleanup.nvgContextHandle, alignment);
      NVGColor nativeColor = NVGColor.calloc();
      nativeColor.r((float)color.getRed() / 255.0F).g((float)color.getGreen() / 255.0F).b((float)color.getBlue() / 255.0F).a((float)color.getAlpha() / 255.0F);
      NanoVG.nvgFillColor(NanoVgCleanup.nvgContextHandle, nativeColor);
      nativeColor.free();
      NanoVG.nvgFontBlur(NanoVgCleanup.nvgContextHandle, blurRadius);
      this.drawTextRaw(text, x, y + 1.0F, textSize);
   }

   public void drawGradientText2(
      String text, float x, float y, float unusedGradientStartX, float gradientY, float gradientEndX, float unusedGradientEndY, float textSize, int alignment, Color unusedStartColor, Color unusedEndColor
   ) {
      NanoVG.nvgTextAlign(NanoVgCleanup.nvgContextHandle, alignment);
      float textWidth = this.getTextWidth(text, textSize);
      gradientEndX = x + textWidth;
      gradientY = y - textSize / 2.0F;
      Color startColor = Color.WHITE;
      Color endColor = Color.YELLOW;
      long context = NanoVgCleanup.nvgContextHandle;
      try (NVGPaint gradientPaint = NVGPaint.calloc();
             NVGColor nativeEndColor = NVGColor.calloc()) {
         NVGColor nativeStartColor = NVGColor.calloc();
         nativeStartColor.r((float)startColor.getRed() / 255.0F).g((float)startColor.getGreen() / 255.0F).b((float)startColor.getBlue() / 255.0F).a((float)startColor.getAlpha() / 255.0F);
         nativeEndColor.r((float)endColor.getRed() / 255.0F).g((float)endColor.getGreen() / 255.0F).b((float)endColor.getBlue() / 255.0F).a((float)endColor.getAlpha() / 255.0F);
         NanoVG.nvgLinearGradient(context, x, gradientY, gradientEndX, gradientY, nativeStartColor, nativeEndColor, gradientPaint);
         NanoVG.nvgFillPaint(NanoVgCleanup.nvgContextHandle, gradientPaint);
         NanoVG.nvgRect(NanoVgCleanup.nvgContextHandle, x, y, textWidth, textSize);
         this.drawTextRaw(text, x, y, textSize);
         NanoVG.nvgFill(NanoVgCleanup.nvgContextHandle);
      }
   }

   public void drawTextShadowed(String text, float x, float y, Color color, boolean shadow) {
      this.drawTextShadowed(text, x, y, this.fontSize, color, shadow);
   }

   public void drawTextLeftAligned(String text, float x, float y, Color color) {
      this.drawTextTopLeft(text, x, y, this.fontSize, color);
   }

   public float getTextWidth(String text, float textSize) {
      if (text == null) {
         return 0.0F;
      } else {
         NanoVG.nvgFontFaceId(NanoVgCleanup.nvgContextHandle, this.fontHandle);
         NanoVG.nvgFontSize(NanoVgCleanup.nvgContextHandle, textSize);
         float[] bounds = new float[4];
         NanoVG.nvgTextBounds(NanoVgCleanup.nvgContextHandle, 0.0F, 0.0F, text, bounds);
         return (bounds[2] - bounds[0]) / 2.0F;
      }
   }

   public void drawTextAlignedShadowed(String text, float x, float y, float textSize, float blurRadius, int alignment, Color color, boolean shadow) {
      if (shadow) {
         this.drawTextWithAlignment(text, x + 0.5F, y + 0.5F, textSize, blurRadius, alignment, new Color(20, 20, 20, color.getAlpha()));
      }

      this.drawTextWithAlignment(text, x, y, textSize, blurRadius, alignment, color);
   }

   public String getFontKey() {
      return this.fontKey;
   }

   public float getCurrentFontHeight() {
      NanoVG.nvgFontFaceId(NanoVgCleanup.nvgContextHandle, this.fontHandle);
      NanoVG.nvgFontSize(NanoVgCleanup.nvgContextHandle, this.fontSize);
      float[] bounds = new float[4];
      NanoVG.nvgTextBounds(NanoVgCleanup.nvgContextHandle, 0.0F, 0.0F, "AaBbCcDdEeFfGgJjYy", bounds);
      return (bounds[3] - bounds[1]) / 2.0F;
   }

   public String truncateToWidth(String text, float maxWidth, float textSize, boolean fromEnd, boolean addEllipsis) {
      if (text == null) {
         return "";
      } else {
         StringBuilder result = new StringBuilder();
         int startIndex = fromEnd ? text.length() - 1 : 0;

         byte direction;
         if (fromEnd) {
            direction = -1;
         } else {
            direction = 1;
         }

         byte step = direction;
         String nextCharacter = "";

         for (int characterIndex = startIndex; characterIndex <= text.length() - 1 && characterIndex >= 0 && this.getTextWidth(result + nextCharacter, textSize) <= maxWidth; characterIndex += step) {
            result.append(text.charAt(characterIndex));
            String followingCharacter;
            if (fromEnd) {
               if (characterIndex == 0) {
                  followingCharacter = "";
               } else {
                  followingCharacter = String.valueOf(text.charAt(characterIndex + step));
               }
            } else if (characterIndex == text.length() - 1) {
               followingCharacter = "";
            } else {
               followingCharacter = String.valueOf(text.charAt(characterIndex + step));
            }

            nextCharacter = followingCharacter;
         }

         if (fromEnd) {
            result.reverse();
         }

         String truncatedText = result.toString();
         if (addEllipsis && !text.equals(truncatedText)) {
            String ellipsizedText = fromEnd ? "..." + truncatedText : truncatedText + "...";

            truncatedText = ellipsizedText;
         }

         return truncatedText;
      }
   }

   public void drawTextLeftAligned(String text, float x, float y, float textSize, Color color) {
      this.drawTextTopLeft(text, x, y, textSize, color);
   }

   public void drawTextCentered(String text, float centerX, float anchorY, float textSize, Color color) {
      float leftX = centerX - this.getTextWidth(text, textSize) / 2.0F;
      float topY = anchorY - this.getFontHeight(textSize);
      int shadowArgb = color.getRGB();
      shadowArgb = (shadowArgb & 16579836) >> 2 | shadowArgb & 0xFF000000;
      this.drawTextTopLeft(text, leftX + 0.5F, topY + 0.5F, textSize, new Color(shadowArgb));
      this.drawTextTopLeft(text, leftX, topY, textSize, color);
   }

   public void drawDefaultSizeTextShadowed(String text, float x, float y, Color color, boolean shadow) {
      this.drawTextShadowed(text, x, y, this.fontSize, color, shadow);
   }

   public float measureWrappedHeight(String remainingText, float maxWidth, int maxLines, float lineSpacing, float textSize) {
      float totalHeight = 0.0F;

      for (int lineNumber = 1; lineNumber <= maxLines; lineNumber++) {
         String lineText = this.truncateToWidth(remainingText, maxWidth, textSize, false, lineNumber == maxLines);
         remainingText = remainingText.replace(lineText.replace("...", ""), "");
         float lineAdvance = !lineText.isEmpty() ? this.getTextHeight(lineText, textSize) + lineSpacing : 0.0F;
         totalHeight += lineAdvance;
      }

      return totalHeight;
   }

   public String truncateToWidth(String text, float maxWidth, float textSize) {
      return this.truncateToWidth(text, maxWidth, textSize, false, false);
   }

   public void drawText(String text, float x, float y, Color color) {
      this.drawTextTopLeft(text, x, y, this.fontSize, color);
   }

   public void drawGradientText(String text, float x, float y, float textSize, int alignment, Color startColor, Color endColor) {
      this.drawGradientText2(text, x, y, x, y, x + this.getTextWidth(text, textSize), y + this.getTextHeight(text, textSize), textSize, alignment, startColor, endColor);
   }

   public void drawTextRaw(String text, float x, float y, float textSize) {
      NanoVG.nvgFontFaceId(NanoVgCleanup.nvgContextHandle, this.fontHandle);
      NanoVG.nvgFontSize(NanoVgCleanup.nvgContextHandle, textSize / 2.0F);
      NanoVG.nvgText(NanoVgCleanup.nvgContextHandle, x, y, text);
   }

   public void drawGlowText(String text, float x, float y, float textSize, Color color) {
      this.drawGlowTextColored(text, x, y, textSize, 3.0F, color, color);
   }

   public float drawWrappedLines(String remainingText, float x, float y, float maxWidth, int maxLines, float lineSpacing, float textSize, Color color) {
      float cursorY = y;

      for (int lineNumber = 1; lineNumber <= maxLines; lineNumber++) {
         String lineText = this.truncateToWidth(remainingText, maxWidth, textSize, false, lineNumber == maxLines);
         remainingText = remainingText.replace(lineText.replace("...", ""), "");
         this.drawTextTopLeft(lineText, x, cursorY, textSize, color);
         float lineAdvance = !lineText.isEmpty() ? this.getTextHeight(lineText, textSize) + lineSpacing : 0.0F;
         cursorY += lineAdvance;
      }

      return cursorY - y;
   }

   public void setLetterSpacing(float spacing) {
      NanoVG.nvgTextLetterSpacing(NanoVgCleanup.nvgContextHandle, spacing);
   }

   public void drawWrappedLinesAligned(String remainingText, float x, float y, float maxWidth, int maxLines, float lineSpacing, float textSize, float blurRadius, int alignment, Color color) {
      float cursorY = y;

      for (int lineNumber = 1; lineNumber <= maxLines; lineNumber++) {
         float effectiveWidth = maxWidth + 2.0F;
         String lineText = this.truncateToWidth(remainingText, effectiveWidth, textSize, false, lineNumber == maxLines);
         remainingText = remainingText.replace(lineText.replace("...", ""), "");
         this.drawTextWithAlignment(lineText, x, cursorY, textSize, blurRadius, alignment, color);
         float lineAdvance = !lineText.isEmpty() ? this.getTextHeight(lineText, textSize) + lineSpacing : 0.0F;
         cursorY += lineAdvance;
      }
   }

   public void drawGlowText(String text, float x, float y, float textSize, float blurRadius, Color color) {
      this.drawGlowTextColored(text, x, y, textSize, blurRadius, color, color);
   }

   public void drawTextWithGlow(String text, float x, float y, float textSize, Color color) {
      this.drawGlowTextColored(text, x, y, textSize, 3.0F, color, color);
   }

   public String truncateToWidth(String text, float maxWidth, boolean fromEnd) {
      return this.truncateToWidth(text, maxWidth, this.fontSize, fromEnd, false);
   }

   public float getTextWidth(String text) {
      return this.getTextWidth(text, this.fontSize);
   }

   public void drawText(String text, float x, float y, float textSize, Color color) {
      this.drawTextTopLeft(text, x, y, textSize, color);
   }

   public void drawTextCentered(String text, float centerX, float anchorY, Color color) {
      float leftX = centerX - this.getTextWidth(text, this.fontSize) / 2.0F;
      float topY = anchorY - this.getFontHeight(this.fontSize);
      float textSize = this.fontSize;
      int shadowArgb = color.getRGB();
      shadowArgb = (shadowArgb & 16579836) >> 2 | shadowArgb & 0xFF000000;
      this.drawTextTopLeft(text, leftX + 0.5F, topY + 0.5F, textSize, new Color(shadowArgb));
      this.drawTextTopLeft(text, leftX, topY, textSize, color);
   }

   public void setFontSize(float textSize) {
      this.fontSize = textSize;
   }

   public void drawTextWithGlow(String text, float x, float y, float textSize, Color foregroundColor, Color glowColor) {
      this.drawGlowTextColored(text, x, y, textSize, 3.0F, foregroundColor, glowColor);
   }

   public NanoVgFontRenderer(String fontKey, String resourceName) {
      this.fontKey = fontKey;

      try {
         try (InputStream fontStream = FontAssetLoader.openFontStream(resourceName + ".ttf")) {
            byte[] fontBytes = fontStream.readAllBytes();
            ByteBuffer nativeFontData = MemoryUtil.memAlloc(fontBytes.length);
            nativeFontData.put(fontBytes).flip();
            this.fontHandle = NanoVG.nvgCreateFontMem(NanoVgCleanup.nvgContextHandle, fontKey, nativeFontData, false);
            this.fontSize = 16.0F;
         }
      } catch (IOException ioException) {
         throw new RuntimeException(ioException);
      }
   }

   public void drawTextShadowed(String text, float x, float y, float textSize, Color color, boolean shadow) {
      if (shadow) {
         this.drawTextTopLeft(text, x + 0.5F, y + 0.5F, textSize, new Color(20, 20, 20, color.getAlpha()));
      }

      this.drawTextTopLeft(text, x, y, textSize, color);
   }

   public void drawTextShadowed2(String text, float x, float y, Color color, boolean darkenOffsetColor) {
      int offsetArgb = color.getRGB();
      if (darkenOffsetColor) {
         offsetArgb = (offsetArgb & 16579836) >> 2 | offsetArgb & 0xFF000000;
      }

      this.drawTextTopLeft(text, x + 0.5F, y + 0.5F, this.fontSize, new Color(offsetArgb));
      this.drawGlowText(text, x, y, color);
   }

   public void drawGradientText(
      String text, float x, float y, float gradientStartX, float gradientStartY, float gradientEndX, float gradientEndY, float textSize, int alignment, Color startColor, Color endColor
   ) {
      this.drawGradientText2(text, x, y, gradientStartX, gradientStartY, gradientEndX, gradientEndY, textSize, alignment, startColor, endColor);
   }

   public float getFontHeight(float textSize) {
      NanoVG.nvgFontFaceId(NanoVgCleanup.nvgContextHandle, this.fontHandle);
      NanoVG.nvgFontSize(NanoVgCleanup.nvgContextHandle, textSize);
      float[] bounds = new float[4];
      NanoVG.nvgTextBounds(NanoVgCleanup.nvgContextHandle, 0.0F, 0.0F, "AaBbCcDdEeFfGgJjYy", bounds);
      return (bounds[3] - bounds[1]) / 2.0F;
   }

   public String truncateToWidth(String text, float maxWidth) {
      return this.truncateToWidth(text, maxWidth, this.fontSize, false, false);
   }

   public void drawGlowTextColored(String text, float x, float y, float textSize, Color foregroundColor, Color glowColor) {
      this.drawGlowTextColored(text, x, y, textSize, 3.0F, foregroundColor, glowColor);
   }

   public float getTextHeight(String text, float textSize) {
      if (text == null) {
         return 0.0F;
      } else if (text.isEmpty()) {
         return this.getFontHeight(textSize);
      } else {
         NanoVG.nvgFontFaceId(NanoVgCleanup.nvgContextHandle, this.fontHandle);
         NanoVG.nvgFontSize(NanoVgCleanup.nvgContextHandle, textSize);
         float[] bounds = new float[4];
         NanoVG.nvgTextBounds(NanoVgCleanup.nvgContextHandle, 0.0F, 0.0F, text, bounds);
         return (bounds[3] - bounds[1]) / 2.0F;
      }
   }

   public void drawGlowTextColored(String text, float x, float y, float textSize, float blurRadius, Color foregroundColor, Color glowColor) {
      NanoVG.nvgTextAlign(NanoVgCleanup.nvgContextHandle, 9);
      NVGColor nativeColor = NVGColor.calloc();
      nativeColor.r((float)glowColor.getRed() / 255.0F).g((float)glowColor.getGreen() / 255.0F).b((float)glowColor.getBlue() / 255.0F).a((float)glowColor.getAlpha() / 255.0F);
      NanoVG.nvgFillColor(NanoVgCleanup.nvgContextHandle, nativeColor);
      nativeColor.free();
      NanoVG.nvgFontBlur(NanoVgCleanup.nvgContextHandle, blurRadius);
      this.drawTextRaw(text, x, y + 1.0F, textSize);
      nativeColor = NVGColor.calloc();
      nativeColor.r((float)foregroundColor.getRed() / 255.0F).g((float)foregroundColor.getGreen() / 255.0F).b((float)foregroundColor.getBlue() / 255.0F).a((float)foregroundColor.getAlpha() / 255.0F);
      NanoVG.nvgFillColor(NanoVgCleanup.nvgContextHandle, nativeColor);
      nativeColor.free();
      NanoVG.nvgFontBlur(NanoVgCleanup.nvgContextHandle, 0.0F);
      this.drawTextRaw(text, x, y + 1.0F, textSize);
   }

   public void drawGlowText(String text, float x, float y, Color color) {
      this.drawGlowTextColored(text, x, y, this.fontSize, 3.0F, color, color);
   }
}
