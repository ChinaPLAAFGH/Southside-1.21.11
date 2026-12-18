package dev.southside.utils.text;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.TextColor;

public class NamedColor {
   public final int rgb;
   public final String name;

   @Override
   public int hashCode() {
      return Integer.hashCode(this.rgb);
   }

   public static NamedColor fromFormatting(ChatFormatting formatting) {
      Integer rgb = formatting == null ? null : formatting.getColor();
      return rgb == null ? null : new NamedColor(rgb, formatting.name());
   }

   @Override
   public boolean equals(Object obj) {
      if (this == obj) {
         return true;
      } else if (obj != null && this.getClass() == obj.getClass()) {
         NamedColor namedColor = (NamedColor)obj;
         return this.rgb == namedColor.rgb;
      } else {
         return false;
      }
   }

   public final String toHexString() {
      return String.format(Locale.ROOT, "#%06X", this.rgb);
   }

   public int getRgb() {
      return this.rgb;
   }

   public static NamedColor fromJson(JsonObject jsonObject) {
      JsonElement name = jsonObject.get("1");
      int rgb = jsonObject.get("2").getAsInt();
      return new NamedColor(rgb, name == null || name.isJsonNull() ? null : name.getAsString());
   }

   private NamedColor(int rgb, String name) {
      this.rgb = rgb & 0xFFFFFF;
      this.name = name;
   }

   public static NamedColor fromRgb(int rgb) {
      return new NamedColor(rgb, null);
   }

   public String getDisplayName() {
      return this.name != null ? this.name : this.toHexString();
   }

   @Override
   public String toString() {
      return this.getDisplayName();
   }

   public NamedColor(NamedColor namedColor) {
      this(namedColor.rgb, namedColor.name);
   }

   public TextColor toTextColor() {
      return TextColor.fromRgb(this.rgb);
   }

}
