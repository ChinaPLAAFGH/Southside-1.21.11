package cc.polyfrost.oneconfig.internal.renderer;

import cc.polyfrost.oneconfig.renderer.font.Font;
import cc.polyfrost.oneconfig.renderer.font.FontHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import org.lwjgl.nanovg.NanoVG;

public class FontHelperImpl implements FontHelper {
   @Override
   public void initialize(long context) {
      for (Font font : Fonts.fonts) {
         try {
            this.loadFont(context, font);
         } catch (Exception exception) {
            exception.printStackTrace();
            throw new RuntimeException("Could not initialize fonts");
         }
      }
      // Inter 等拉丁字体没有中文字形：挂上文泉驿作为回退，绘制和测宽都会用它，光标和文字才能对齐
      if (Fonts.WQY.isLoaded()) {
         for (Font font : Fonts.fonts) {
            if (font != Fonts.WQY && font.isLoaded()) {
               NanoVG.nvgAddFallbackFontId(context, font.getHandle(), Fonts.WQY.getHandle());
            }
         }
      }
   }

   @Override
   public void loadFont(long context, Font font) {
      if (!font.isLoaded()) {
         font.setHandle(NanoVG.nvgCreateFontMem(context, font.getName(), font.getBuffer(), false));
         if (font.getHandle() == -1) {
            throw new RuntimeException("Failed to initialize font " + font.getName());
         } else {
            font.setLoaded(true);
         }
      }
   }
}
