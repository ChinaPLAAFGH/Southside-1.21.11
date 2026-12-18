package cc.polyfrost.oneconfig.config.elements;

import cc.polyfrost.oneconfig.config.data.Mod;
import java.util.LinkedHashMap;

public class OptionPage {
   public final String name;
   public final Mod owner;
   public final LinkedHashMap<String, OptionCategory> categories = new LinkedHashMap<>();

   public OptionPage(String name, Mod owner) {
      this.name = name;
      this.owner = owner;
   }
}
