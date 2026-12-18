package dev.southside.module.impl.client;

import dev.southside.module.Category;
import dev.southside.module.Module;
import cc.polyfrost.oneconfig.config.options.impl.Switch;

public class Renders extends Module {
   public static Renders renders;
   public final Switch msaa = new Switch("MSAA", "抗锯齿。", true);

   @Override
   public void onEnable() {
      this.setEnabled(false);
   }

   public Renders() {
      super(Category.Client, "Renders", "渲染。");
      renders = this;
   }
}
