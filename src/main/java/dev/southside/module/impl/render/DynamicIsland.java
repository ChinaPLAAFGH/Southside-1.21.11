package dev.southside.module.impl.render;

import cc.polyfrost.oneconfig.config.options.impl.HUD;
import cc.polyfrost.oneconfig.hud.Position;
import dev.southside.gui.hud.DynamicIslandHud;
import dev.southside.module.Category;
import dev.southside.module.Module;

public class DynamicIsland extends Module {
   public final HUD dynamicIsland = new HUD(
      "Dynamic Island",
      new DynamicIslandHud(0.0F, 6.0F, Position.AnchorPosition.TOP_CENTER.ordinal(), 1.0F)
   );

   public DynamicIsland() {
      super(Category.Render, "DynamicIsland", "Dynamic island HUD", true);
   }
}
