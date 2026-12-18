package dev.southside.module.impl.render;

import cc.polyfrost.oneconfig.config.options.impl.HUD;
import dev.southside.gui.hud.PaperDollHudElement;
import dev.southside.module.Category;
import dev.southside.module.Module;

public final class PaperDoll extends Module {
   public final HUD paperDoll = new HUD("Paper Doll", new PaperDollHudElement());

   public PaperDoll() {
      super(Category.Render, "PaperDoll", "在左上角显示基岩版风格的玩家模型。");
   }
}
