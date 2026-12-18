package dev.southside.module.impl.misc;

import dev.southside.Southside;
import dev.southside.module.Category;
import dev.southside.module.Module;
import cc.polyfrost.oneconfig.config.options.impl.Switch;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

public class ChatBypass extends Module {
   private static final int BRAILLE_ROWS = 4;
   public final Switch addComma = new Switch("Add Comma", true);

   public static boolean isAddCommaEnabled() {
      ChatBypass chatBypass = Southside.INSTANCE.getModuleManager().getModuleByClass(ChatBypass.class);
      return chatBypass.addComma.getValue();
   }

   public static String[] splitGlyphBits(char character) {
      int[][] bitmap = renderGlyphBitmap(character);
      StringBuilder[] lines = new StringBuilder[BRAILLE_ROWS];
      for (int line = 0; line < lines.length; line++) {
         lines[line] = new StringBuilder();
      }

      String[] result = new String[BRAILLE_ROWS];
      for (int row = 0; row < 16; row += 4) {
         for (int column = 0; column < 16; column += 2) {
            // One output character contains a 4-by-2 cell, in Unicode braille dot order.
            int dots = bitmap[row][column]
               + bitmap[row + 1][column] * 2
               + bitmap[row + 2][column] * 4
               + bitmap[row][column + 1] * 8
               + bitmap[row + 1][column + 1] * 16
               + bitmap[row + 2][column + 1] * 32
               + bitmap[row + 3][column] * 64
               + bitmap[row + 3][column + 1] * 128;
            lines[row / 4].append((char)(0x2800 + dots));
         }
      }

      for (int line = 0; line < result.length; line++) {
         result[line] = lines[line].toString();
      }
      return result;
   }

   public static String bypassFilter(String message) {
      if (message.isEmpty() || message.startsWith("/") || message.startsWith(".")) {
         return message;
      }

      boolean appendComma = isAddCommaEnabled();
      StringBuilder output = new StringBuilder();
      for (char character : message.toCharArray()) {
         if (character == 'L') {
            output.append('Ｌ');
         } else if (character == 'l') {
            output.append('ｌ');
         } else {
            output.append(character);
         }

         if (appendComma) {
            output.append(',');
         }
      }
      return output.toString();
   }

   public static String[] bypassFilterMultiline(String message) {
      String trimmed = message.trim();
      if (trimmed.isEmpty()) {
         return null;
      }

      StringBuilder[] lines = new StringBuilder[BRAILLE_ROWS];
      for (int row = 0; row < lines.length; row++) {
         lines[row] = new StringBuilder();
      }

      for (int index = 0; index < trimmed.length(); index++) {
         String[] glyphLines = splitGlyphBits(trimmed.charAt(index));
         for (int row = 0; row < lines.length; row++) {
            lines[row].append(glyphLines[row]);
         }
      }

      String[] result = new String[BRAILLE_ROWS];
      for (int row = 0; row < result.length; row++) {
         result[row] = lines[row].toString();
      }
      return result;
   }

   public static int[][] renderGlyphBitmap(char character) {
      BufferedImage image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_RGB);
      Graphics2D graphics = image.createGraphics();
      graphics.setColor(Color.WHITE);
      graphics.fillRect(0, 0, 16, 16);
      graphics.setFont(new Font("Courier", Font.PLAIN, 12));
      graphics.setColor(Color.BLACK);
      graphics.drawString(String.valueOf(character), 0, 12);
      int[][] bitmap = new int[16][16];
      for (int row = 0; row < 16; row++) {
         for (int column = 0; column < 16; column++) {
            bitmap[row][column] = image.getRGB(column, row) == Color.WHITE.getRGB() ? 0 : 1;
         }
      }
      graphics.dispose();
      return bitmap;
   }

   public ChatBypass() {
      super(Category.Misc, "ChatBypass");
   }

}
