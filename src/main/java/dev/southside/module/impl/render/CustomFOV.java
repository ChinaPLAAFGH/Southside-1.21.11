package dev.southside.module.impl.render;

import cc.polyfrost.oneconfig.config.options.impl.Slider;
import dev.southside.event.events.UpdateFoVEvent;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.orbit.EventHandler;

public class CustomFOV extends Module {
   public final Slider fov = new Slider("FOV", 90, 10, 300, 1);

   public CustomFOV() {
      super(Category.Render, "CustomFOV", "自定义视角场大小。");
   }

   @EventHandler
   public void onFov(UpdateFoVEvent event) {
      int vanillaFov = mc.options.fov().get();
      if (vanillaFov != 0) {
         event.setFovMultiplier(fov.getValue().floatValue() / vanillaFov);
      }
   }
}
