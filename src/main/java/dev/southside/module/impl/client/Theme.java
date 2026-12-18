package dev.southside.module.impl.client;

import cc.polyfrost.oneconfig.config.options.impl.Dropdown;
import cc.polyfrost.oneconfig.config.options.impl.Slider;
import dev.southside.module.Category;
import dev.southside.module.Module;
import java.awt.Color;

public class Theme extends Module {
   public static final Dropdown colorMode = new Dropdown("Color", "Sky", "Sky");
   public static final Slider colorSpeed = new Slider("Color Speed", 18, 1, 54, 1);

   public Theme() {
      super(Category.Client, "Theme", "主题");
   }

   public static Color getColor(int offset) {
      return switch (colorMode.getCurrentValue()) {
         case "Sky" -> {
            int speed = colorSpeed.getValue().intValue();
            int degrees = (int)((System.currentTimeMillis() / (long)speed + (long)offset) % 360L);
            float hue = (float)(degrees / 360.0);
            yield Color.getHSBColor(hue < 0.5F ? -hue : hue, 0.5F, 1.0F);
         }
         default -> Color.WHITE;
      };
   }

   @Override
   public void onEnable() {
      setEnabled(false);
   }
}
