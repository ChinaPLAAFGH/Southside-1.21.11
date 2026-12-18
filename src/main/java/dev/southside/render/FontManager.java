package dev.southside.render;

import dev.southside.render.nanovg.NanoVgFontRenderer;
import java.util.ArrayList;
import java.util.List;

public class FontManager {
   public static List<NanoVgFontRenderer> fonts = new ArrayList<>();
   public static NanoVgFontRenderer defaultFont;

   public static String[] getFontNames() {
      String[] fontNames = new String[fonts.size()];

      for (int fontIndex = 0; fontIndex < fonts.size(); fontIndex++) {
         NanoVgFontRenderer fontRenderer = fonts.get(fontIndex);
         fontNames[fontIndex] = fontRenderer.getFontKey();
      }

      return fontNames;
   }
}
