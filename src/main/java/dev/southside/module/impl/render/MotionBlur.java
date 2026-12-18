package dev.southside.module.impl.render;

import cc.polyfrost.oneconfig.config.options.impl.Slider;
import com.google.gson.JsonObject;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.utils.render.MotionBlurRenderer;
import java.util.Map;

public final class MotionBlur extends Module {
   public final Slider persistence = new Slider("Trail Half-Life (ms)", 35, 10, 100, 5);
   private final MotionBlurRenderer renderer = new MotionBlurRenderer();

   public MotionBlur() {
      super(Category.Render, "MotionBlur", "动态模糊：为世界画面添加短暂残影，保留 HUD 清晰。");
   }

   @Override
   public void load(JsonObject root) {
      loadWithLegacyLabels(root, Map.of(persistence.getLabel(), "残影半衰期 (ms)"));
   }

   public void render() {
      if (!isEnabled() || mc.level == null) {
         if (renderer.close()) {
            dev.southside.utils.render.OpenGlTargets.bind(mc.getMainRenderTarget(), true);
         }
      } else if (mc.screen != null || mc.getOverlay() != null || !mc.isWindowActive()) {
         renderer.invalidate();
      } else {
         renderer.render(mc.getMainRenderTarget(), mc.level, mc.getCameraEntity(), mc.options.getCameraType(),
            persistence.getValue().doubleValue());
      }
   }

   public void release() {
      renderer.close();
   }

   @Override
   public void onDisable() {
      renderer.invalidate();
   }
}
