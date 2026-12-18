package cc.polyfrost.oneconfig.renderer.font;

import java.util.ArrayList;
import java.util.List;

public class Fonts {
   public static final List<Font> fonts = new ArrayList<>();
   public static final Font BOLD = registerFont("inter-bold", "/assets/oneconfig/font/bold.otf");
   public static final Font SEMIBOLD = registerFont("inter-semibold", "/assets/oneconfig/font/semibold.ttf");
   public static final Font REGULAR = registerFont("inter-regular", "/assets/oneconfig/font/regular.ttf");
   public static final Font defaultFont = REGULAR;
   public static final Font MINECRAFT_REGULAR = registerFont("mc-regular", "/assets/oneconfig/font/minecraft-regular.otf");
   public static final Font MINECRAFT_BOLD = registerFont("mc-bold", "/assets/oneconfig/font/minecraft-bold.otf");
   public static final Font WQY = registerFont("wqy", "/assets/southside/fonts/ui/wqy_microhei.ttf");
   public static final Font jelloLight = registerFont("jello-light", "/assets/southside/fonts/ui/jellolight.ttf");
   public static final Font jelloMedium = registerFont("jello-medium", "/assets/southside/fonts/ui/jellomedium.ttf");
   public static final Font jelloRegular = registerFont("jello-regular", "/assets/southside/fonts/ui/jelloregular.ttf");

   public static Font registerFont(String name, String path) {
      Font font = new Font(name, path);
      fonts.add(font);
      return font;
   }
}
