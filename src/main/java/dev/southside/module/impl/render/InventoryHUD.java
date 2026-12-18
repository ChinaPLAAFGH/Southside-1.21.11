package dev.southside.module.impl.render;

import dev.southside.gui.hud.InventoryHudElement;
import dev.southside.module.Category;
import dev.southside.module.Module;
import cc.polyfrost.oneconfig.config.options.impl.HUD;
import cc.polyfrost.oneconfig.config.options.impl.Dropdown;

public class InventoryHUD extends Module {
   public static final Dropdown modeSetting = new Dropdown("Style", "Default", "Default", "Simple");
   public final HUD inventory = new HUD("Inventory", new InventoryHudElement());

   public InventoryHUD() {
      super(Category.Render, "InventoryHUD", "Display inventory on screen");
   }

}
