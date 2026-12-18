package dev.southside.module.impl.render;

import dev.southside.gui.hud.ScoreboardElement;
import dev.southside.module.Category;
import dev.southside.module.Module;
import cc.polyfrost.oneconfig.config.options.impl.HUD;
import cc.polyfrost.oneconfig.config.options.impl.Dropdown;

public class ScoreBoard extends Module {
   public final Dropdown style = new Dropdown("Style", "Modern", "Modern", "Vanilla", "Simple");
   public final HUD scoreBoard = new HUD("ScoreBoard", new ScoreboardElement(20.0F, 20.0F, 1.0F));

   public ScoreBoard() {
      super(Category.Render, "ScoreBoard", "计分板");
   }
}
