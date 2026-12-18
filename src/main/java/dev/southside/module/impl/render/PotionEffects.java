package dev.southside.module.impl.render;

import dev.southside.gui.hud.PotionHud;
import dev.southside.module.Category;
import dev.southside.module.Module;
import cc.polyfrost.oneconfig.config.options.impl.HUD;
import cc.polyfrost.oneconfig.config.options.impl.Dropdown;

public class PotionEffects extends Module {
   public static final Dropdown modeSetting = new Dropdown("Style", "Default", "Default", "Simple");
   public final HUD potionHUD = new HUD("Potion HUD", new PotionHud(10.0F, 80.0F, 1.0F));

   public PotionEffects() {
      super(Category.Render, "PotionEffects", "药水显示");
   }
}
