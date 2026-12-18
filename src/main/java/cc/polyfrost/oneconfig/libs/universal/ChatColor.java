package cc.polyfrost.oneconfig.libs.universal;

import java.awt.Color;

public class ChatColor {
   public static final ChatColor BLACK = new ChatColor('0', new Color(0x000000), false);
   public static final ChatColor DARK_BLUE = new ChatColor('1', new Color(0x0000AA), false);
   public static final ChatColor DARK_GREEN = new ChatColor('2', new Color(0x00AA00), false);
   public static final ChatColor DARK_AQUA = new ChatColor('3', new Color(0x00AAAA), false);
   public static final ChatColor DARK_RED = new ChatColor('4', new Color(0xAA0000), false);
   public static final ChatColor DARK_PURPLE = new ChatColor('5', new Color(0xAA00AA), false);
   public static final ChatColor GOLD = new ChatColor('6', new Color(0xFFAA00), false);
   public static final ChatColor GRAY = new ChatColor('7', new Color(0xAAAAAA), false);
   public static final ChatColor DARK_GRAY = new ChatColor('8', new Color(0x555555), false);
   public static final ChatColor BLUE = new ChatColor('9', new Color(0x5555FF), false);
   public static final ChatColor GREEN = new ChatColor('a', new Color(0x55FF55), false);
   public static final ChatColor AQUA = new ChatColor('b', new Color(0x55FFFF), false);
   public static final ChatColor RED = new ChatColor('c', new Color(0xFF5555), false);
   public static final ChatColor LIGHT_PURPLE = new ChatColor('d', new Color(0xFF55FF), false);
   public static final ChatColor YELLOW = new ChatColor('e', new Color(0xFFFF55), false);
   public static final ChatColor WHITE = new ChatColor('f', new Color(0xFFFFFF), false);
   public static final ChatColor MAGIC = new ChatColor('k', null, true);
   public static final ChatColor BOLD = new ChatColor('l', null, true);
   public static final ChatColor STRIKETHROUGH = new ChatColor('m', null, true);
   public static final ChatColor UNDERLINE = new ChatColor('n', null, true);
   public static final ChatColor ITALIC = new ChatColor('o', null, true);
   public static final ChatColor RESET = new ChatColor('r', null, false);
   public static final char COLOR_CHAR = '§';
   private final char formatChar;
   private final Color color;
   private final boolean isFormat;

   public ChatColor(char formatChar, Color color, boolean isFormat) {
      this.formatChar = formatChar;
      this.color = color;
      this.isFormat = isFormat;
   }

   public String getChar() {
      return String.valueOf(COLOR_CHAR) + this.formatChar;
   }

}
