package dev.southside.utils.render;

import java.io.InputStream;

public class FontAssetLoader {
   public static InputStream openFontStream(String fileName) {
      try {
         String resourcePath = "/assets/southside/fonts/ui/" + fileName;
         return FontAssetLoader.class.getResourceAsStream(resourcePath);
      } catch (Exception exception) {
         return null;
      }
   }
}
