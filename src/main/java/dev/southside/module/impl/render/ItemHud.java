package dev.southside.module.impl.render;

import dev.southside.gui.hud.ItemCounterHudElement;
import dev.southside.module.Category;
import dev.southside.module.Module;
import cc.polyfrost.oneconfig.config.options.impl.HUD;

public class ItemHud extends Module {
   public final HUD itemHUD = new HUD("Item HUD", new ItemCounterHudElement(20.0F, 120.0F, 1.0F));

   public ItemHud() {
      super(Category.Render, "ItemHud", "物资统计HUD");
   }
}
