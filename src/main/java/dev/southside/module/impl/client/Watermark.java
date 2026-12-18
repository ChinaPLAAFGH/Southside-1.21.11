package dev.southside.module.impl.client;

import dev.southside.gui.hud.WatermarkHud;
import dev.southside.module.Category;
import dev.southside.module.Module;
import cc.polyfrost.oneconfig.config.options.impl.HUD;
import cc.polyfrost.oneconfig.config.options.impl.Dropdown;
import cc.polyfrost.oneconfig.config.options.impl.Text;

public class Watermark extends Module {
   public final Dropdown style = new Dropdown("Style", new String[]{"Southside", "Southside", "SigmaJello", "Old", "Retro"}, "Watermark Style", 1, 0);
   public final Text clientName = new Text("Client Name", "请输入客户端名称", false, false, "Watermark显示的客户端名称", 1, "Southside");
   public final HUD watermark = new HUD("Watermark", new WatermarkHud());

   public Watermark() {
      super(Category.Client, "Watermark", "漏狗", true);
   }

   public Dropdown getStyle() {
      return this.style;
   }
}
