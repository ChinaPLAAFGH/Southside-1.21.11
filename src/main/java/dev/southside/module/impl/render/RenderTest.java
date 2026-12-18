package dev.southside.module.impl.render;

import dev.southside.gui.hud.RenderTestElement;
import dev.southside.module.Category;
import dev.southside.module.Module;
import cc.polyfrost.oneconfig.config.options.impl.HUD;

public class RenderTest extends Module {
   public final HUD potionHUD = new HUD("Potion HUD", new RenderTestElement(10.0F, 80.0F, 1.0F));

   public RenderTest() {
      super(Category.Render, "RenderTest", "绘制测试。");
   }
}
