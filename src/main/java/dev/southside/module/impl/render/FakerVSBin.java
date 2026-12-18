package dev.southside.module.impl.render;

import cc.polyfrost.oneconfig.config.options.impl.Slider;
import cc.polyfrost.oneconfig.config.options.impl.Text;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import dev.southside.event.events.Render2DEvent;
import dev.southside.gui.hud.HudLabelMetrics;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.orbit.EventHandler;

public class FakerVSBin extends Module {
   public final Text scrollText = new Text("Scroll Text", "请输入滚动文本", false, false, "在屏幕上方滚动显示的文本内容", 2, "本影片由東方紅對戰平臺傾情贊助  本影片資源僅供學習交流使用,切勿用於其他用途");
   public final Slider fontSize = new Slider("Font Size", 14.0F, 8.0F, 30.0F, 1.0F);
   public final Slider scrollSpeed = new Slider("Scroll Speed", 2.0F, 0.5F, 10.0F, 0.5F);
   private final HudLabelMetrics metrics = new HudLabelMetrics();
   private float scrollOffset;

   public FakerVSBin() {
      super(Category.Render, "FakerVSBin", "滚动字幕赞助商广告。");
   }

   @Override
   public void onEnable() {
      scrollOffset = 0.0F;
   }

   @EventHandler
   public void onRender(Render2DEvent event) {
      String text = scrollText.getValue();
      if (mc.getWindow() == null || text == null || text.isEmpty()) {
         return;
      }
      NanoVGHelper renderer = NanoVGHelper.INSTANCE;
      renderer.setupAndDraw(true, context -> drawScrollingText(renderer, context, text));
   }

   private void drawScrollingText(NanoVGHelper renderer, long context, String text) {
      float size = fontSize.getValue().floatValue();
      int width = mc.getWindow().getGuiScaledWidth();
      metrics.measure(context, text, size, Fonts.WQY);
      float textWidth = metrics.width();
      float x = width - scrollOffset;
      float y = mc.getWindow().getGuiScaledHeight() / 5.0F - metrics.height() / 2.0F;
      renderer.drawText(context, text, x + 1.0F, y + 1.0F, 0x96000000, size, Fonts.WQY);
      renderer.drawText(context, text, x, y, 0xE6FFFFFF, size, Fonts.WQY);
      scrollOffset += scrollSpeed.getValue().floatValue();
      if (scrollOffset > width + textWidth) {
         scrollOffset = 0.0F;
      }
   }
}
