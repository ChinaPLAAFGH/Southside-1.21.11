package dev.southside.gui.hud;

import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.asset.AssetHelper;
import cc.polyfrost.oneconfig.renderer.asset.NVGAsset;
import cc.polyfrost.oneconfig.renderer.font.Font;
import dev.southside.Southside;
import dev.southside.gui.animation.EasedValue;
import dev.southside.gui.animation.Easing;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.utils.MinecraftInstance;
import java.util.ArrayList;
import java.util.List;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.nanovg.NVGPaint;
import org.lwjgl.nanovg.NanoVG;

public class ArrayListRenderer implements MinecraftInstance {
   private static final String SHADOW_TEXTURE = "/assets/southside/textures/gui/hud/arraylist/shadow.png";
   private Font measuredFont;
   private long measuredContext;
   private int measuredGuiScale;
   private float lineHeight;
   private float visibleHeight = 10.0F;
   private final List<ArrayListEntry> entries = new ArrayList<>();

   public ArrayListRenderer() {
      for (Module module : Southside.INSTANCE.getModuleManager().getConfigModules()) {
         if (module.getCategory() != Category.Render) {
            entries.add(new ArrayListEntry(module));
         }
      }
   }

   public float getListWidth() {
      return entries.isEmpty() ? 0.0F : entries.getFirst().textWidth / (float) client.getWindow().getGuiScale();
   }

   public float getVisibleListHeight() {
      return visibleHeight / client.getWindow().getGuiScale();
   }

   public void renderList(Font font) {
      boolean visible = false;
      for (ArrayListEntry entry : entries) {
         entry.enabled = entry.module.isEnabled();
         double fade = entry.fadeAnim.getValueAnimated(entry.enabled ? 1.0 : 0.0);
         visible |= entry.enabled || fade > 0.0;
      }
      if (!visible) {
         visibleHeight = 10.0F;
         return;
      }
      NanoVGHelper renderer = NanoVGHelper.INSTANCE;
      // Legacy Jello geometry uses framebuffer pixels; HUD size queries return GUI units.
      renderer.setupAndDraw(false, vg -> {
         int guiScale = client.getWindow().getGuiScale();
         boolean metricsChanged = font != measuredFont || vg != measuredContext || guiScale != measuredGuiScale;
         if (metricsChanged) {
            lineHeight = renderer.getTextHeight(vg, 20.0F, font);
            measuredFont = font;
            measuredContext = vg;
            measuredGuiScale = guiScale;
         }
         boolean sort = false;
         for (ArrayListEntry entry : entries) {
            String name = entry.module.getDisplayName();
            if (metricsChanged || !name.equals(entry.name)) {
               entry.name = name;
               entry.textWidth = renderer.getTextWidth(vg, name, 20.0F, font);
               sort = true;
            }
         }
         if (sort) entries.sort((a, b) -> Float.compare(b.textWidth, a.textWidth));
         float right = client.getWindow().getWidth() - 10.0F;
         float offset = 0.0F;
         var assets = AssetHelper.INSTANCE;
         NVGAsset shadow = assets.loadImage(vg, SHADOW_TEXTURE, ArrayListRenderer.class) ? assets.getNVGImage(SHADOW_TEXTURE) : null;
         try (var stack = MemoryStack.stackPush()) {
            NVGPaint paint = NVGPaint.malloc(stack);
            for (ArrayListEntry entry : entries) {
               float y = 20.0F + (float)entry.slideAnim.getValueAnimated(offset);
               if (entry.enabled) offset += lineHeight + 5.0F;
               float fade = (float)entry.fadeAnim.getValue();
               if (!entry.enabled && fade <= 0.0F) continue;
               float x = right - entry.textWidth;
               if (entry.enabled && shadow != null) {
                  float w = entry.textWidth + 64.0F, h = lineHeight + 48.0F;
                  NanoVG.nvgImagePattern(vg, x - 24, y - 24, w, h, 0, shadow.getImage(), 0.57F, paint);
                  NanoVG.nvgBeginPath(vg);
                  NanoVG.nvgRect(vg, x - 24, y - 24, w, h);
                  NanoVG.nvgFillPaint(vg, paint);
                  NanoVG.nvgFill(vg);
               }
               NanoVG.nvgSave(vg);
               try {
                  float cx = x + entry.textWidth / 2, cy = y + lineHeight / 2;
                  renderer.translate(vg, cx, cy);
                  renderer.scale(vg, fade, fade);
                  renderer.translate(vg, -cx, -cy);
                  int color = (Math.round(fade * 0.95F * 255) << 24) | 0xFFFFFF;
                  renderer.drawText(vg, entry.name, x, y, color, 20.0F, font);
               } finally {
                  NanoVG.nvgRestore(vg);
               }
            }
         }
         visibleHeight = offset + 10.0F;
      });
   }

   private static final class ArrayListEntry {
      private final Module module;
      private final EasedValue fadeAnim = new EasedValue(Easing.EASE_OUT_EXPO, 500L);
      private final EasedValue slideAnim = new EasedValue(Easing.EASE_OUT_EXPO, 500L);
      private boolean enabled;
      private String name;
      private float textWidth;

      private ArrayListEntry(Module module) {
         this.module = module;
      }
   }
}
