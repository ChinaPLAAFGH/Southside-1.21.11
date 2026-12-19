package dev.southside.gui.hud;

import cc.polyfrost.oneconfig.config.options.impl.Dropdown;
import cc.polyfrost.oneconfig.config.options.impl.Switch;
import cc.polyfrost.oneconfig.hud.Hud;
import cc.polyfrost.oneconfig.internal.assets.SVGs;
import cc.polyfrost.oneconfig.libs.universal.UMatrixStack;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.asset.AssetHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import dev.southside.Southside;
import dev.southside.module.impl.client.Theme;
import dev.southside.module.impl.client.Watermark;
import dev.southside.render.FontManager;
import dev.southside.render.nanovg.ContinuousCorners;
import dev.southside.render.nanovg.NanoVgCleanup;
import dev.southside.render.nanovg.NanoVgFontRenderer;
import dev.southside.render.nanovg.NanoVgPainter;
import dev.southside.utils.render.Glass;
import java.awt.Color;
import net.minecraft.client.gui.GuiGraphics;
import org.lwjgl.nanovg.NVGColor;
import org.lwjgl.nanovg.NVGPaint;
import org.lwjgl.nanovg.NanoVG;

public class WatermarkHud extends Hud {
   public final Dropdown subtitleContent = new Dropdown("Subtitle Content",
      new String[]{"None", "FPS", "Player Role name", "Playtime", "Ping", "Southside", "Auto Switch"},
      "Choose the watermark subtitle", 6, 1);
   public final Switch backgroundGlow = new Switch("Background Glow", false);
   private float targetPanelWidth, compactHeight;
   private String measuredName, measuredSubtitle, compactText;
   private int measuredGuiScale;
   private long measuredContext, playtimeSecond = -1;
   private String playtimeText;
   private float animatedPanelWidth;
   private float panelWidth;
   private float panelHeight;
   private int subtitleIndex = 1;
   private long lastSubtitleSwitch;
   private float subtitleFade = 1.0F;
   private String previousSubtitle = "";
   private boolean fading;
   private final long startTime = System.currentTimeMillis();
   private Watermark watermarkModule;

   @Override
   public float getHeight(float scale, boolean editing) {
      if (watermarkModule == null) {
         return 50.0F * scale;
      }
      String style = watermarkModule.getStyle().getCurrentValue();
      if ("Old".equals(style)) {
         return 28.0F * scale + 16.0F * scale;
      }
      if ("SigmaJello".equals(style)) {
         return 104.0F * scale;
      }
      if ("Southside".equals(style)) {
         return (panelHeight > 0.0F ? panelHeight : 50.0F) * scale;
      }
      if ("Retro".equals(style)) {
         return 75.0F * scale;
      }
      return panelHeight * scale;
   }

   @Override
   public float getWidth(float scale, boolean editing) {
      if (watermarkModule == null) {
         return 200.0F * scale;
      }
      String style = watermarkModule.getStyle().getCurrentValue();
      if ("Old".equals(style)) {
         return 350.0F * scale + 16.0F * scale;
      }
      if ("Southside".equals(style)) {
         float width = animatedPanelWidth > 0.0F ? animatedPanelWidth : targetPanelWidth;
         return (width <= 0.0F ? 200.0F : width) * scale;
      }
      if ("Retro".equals(style)) {
         return Math.max(240.0F, panelWidth) * scale;
      }
      return 200.0F * scale;
   }

   @Override
   public void draw(GuiGraphics context, UMatrixStack matrices, float x, float y, float scale, boolean editing) {
      if (watermarkModule == null) {
         watermarkModule = Southside.INSTANCE.getModuleManager().getModuleByClass(Watermark.class);
      }
      if (client.getConnection() != null) {
         NanoVGHelper renderer = NanoVGHelper.INSTANCE;
         renderer.setupAndDraw(true, vg -> drawPanel(renderer, vg, x, y, scale, editing));
      }
   }

   private void drawPanel(NanoVGHelper renderer, long vg, float x, float y, float scale, boolean editing) {
      switch (watermarkModule.getStyle().getCurrentValue()) {
         case "Southside" -> drawCompactPanel(renderer, vg, x, y, scale, editing);
         case "SigmaJello" -> drawImagePanel(renderer, vg);
         case "Retro" -> drawLogoPanel(renderer, vg, x, y, scale);
         default -> drawClassicPanel(x, y, scale);
      }
   }

   private String getClientName() {
      String name = watermarkModule.clientName.getValue();
      return name != null && !name.isBlank() ? name.trim() : "Southside";
   }

   private void drawCompactPanel(NanoVGHelper renderer, long vg, float x, float y, float scale, boolean editing) {
      String name = getClientName();
      String subtitle = getSubtitle();
      int guiScale = client.getWindow().getGuiScale();
      if (vg != measuredContext || guiScale != measuredGuiScale || !name.equals(measuredName) || !subtitle.equals(measuredSubtitle)) {
         measuredName = name;
         measuredSubtitle = subtitle;
         compactText = subtitle.isEmpty() ? name + " NextGen" : name + " NextGen · " + subtitle;
         targetPanelWidth = renderer.getTextWidth(vg, compactText, 10.0F, Fonts.SEMIBOLD) + 28.0F;
         if (vg != measuredContext || guiScale != measuredGuiScale) compactHeight = renderer.getTextHeight(vg, 10.0F, Fonts.SEMIBOLD) * 2.0F;
         measuredContext = vg;
         measuredGuiScale = guiScale;
      }
      panelHeight = compactHeight;
      animatedPanelWidth += (targetPanelWidth - animatedPanelWidth) * 0.15F;
      float width = getWidth(scale, editing);
      float height = getHeight(scale, editing);
      Glass.panel(vg, x, y, width, height, 5.0F * scale, Glass.Style.DARK, 1.0F, 8.0F * scale);
      if (backgroundGlow.getValue()) {
         renderer.drawDropShadow(vg, x, y, width, height, 10.0F * scale, 0.0F,
            5.0F * scale, new Color(96, 165, 250, 170));
      }
      renderer.drawSvg(vg, SVGs.SOUTHSIDE, x + 5.0F * scale, y + 2.0F * scale,
         15.0F * scale, 15.0F * scale, -1, 3.0F);
      int textColor = new Color(255, 255, 255, (int) (255.0F * subtitleFade)).getRGB();
      renderer.drawText(vg, compactText, x + 22.0F * scale, y + 10.5F * scale,
         textColor, 10.0F * scale, Fonts.SEMIBOLD);
   }

   private void drawImagePanel(NanoVGHelper renderer, long vg) {
      AssetHelper assets = AssetHelper.INSTANCE;
      if (assets.loadImage(vg, "/assets/southside/textures/gui/hud/watermark/watermark.png", Watermark.class)) {
         renderer.drawImage(vg, "/assets/southside/textures/gui/hud/watermark/watermark.png", 0.0F, 0.0F, 170.0F, 104.0F, Watermark.class);
      }
   }

   private void drawLogoPanel(NanoVGHelper renderer, long vg, float x, float y, float scale) {
      String name = getClientName();
      float textWidth = renderer.getTextWidth(vg, name, 25.0F * scale, Fonts.SEMIBOLD);
      float width = Math.max(240.0F * scale, 89.0F * scale + textWidth);
      float height = 75.0F * scale;
      panelWidth = width / scale;
      panelHeight = height / scale;
      float radius = 12.0F * scale;
      float logoPanelWidth = 65.0F * scale;
      Glass.panelVarying(vg, x + logoPanelWidth, y, width - logoPanelWidth, height,
         0.0F, radius, radius, 0.0F, Glass.Style.DARK, 1.0F, 0.0F);
      Glass.panelVarying(vg, x, y, logoPanelWidth, height,
         radius, 0.0F, 0.0F, radius, Glass.Style.LIGHT, 1.0F, 0.0F);
      renderer.drawText(vg, name, x + logoPanelWidth + 12.0F * scale, y + 31.0F * scale,
         -1, 25.0F * scale, Fonts.SEMIBOLD);
      renderer.drawText(vg, "Next Generation", x + logoPanelWidth + 12.0F * scale, y + 53.0F * scale,
         0xFFC8C8C8, 18.0F * scale, Fonts.REGULAR);
      float logoSize = 50.0F * scale;
      float logoX = x + (logoPanelWidth - logoSize) / 2.0F;
      float logoY = y + (height - logoSize) / 2.0F;
      renderer.drawSvg(vg, SVGs.SOUTHSIDE, logoX, logoY, logoSize, logoSize, 0xFF000000, 30.0F);
   }

   private void drawClassicPanel(float x, float y, float scale) {
      String name = getClientName() + "   ";
      String version = "nextgen";
      float nameSize = 28.0F * scale;
      float versionSize = 20.0F * scale;
      NanoVgFontRenderer font = FontManager.defaultFont;
      float textWidth = font.getTextWidth(name, nameSize) + font.getTextWidth(version, versionSize);
      float nameWidth = font.getTextWidth(name, nameSize);
      float padding = 8.0F * scale;
      float width = padding * 2.0F + textWidth;
      float height = font.getFontHeight(nameSize) + padding * 2.0F;
      drawClassicBackground(x, y, width, height, 8.0F * scale);

      font.drawTextLeftAligned(name, x + padding, y + padding, nameSize, Theme.getColor(0));
      float versionX = x + padding + nameWidth;
      float versionY = y + font.getFontHeight(nameSize) / 2.0F + padding - font.getFontHeight(versionSize) / 2.0F;
      font.drawTextTopLeft(version, versionX + 0.5F, versionY + 0.5F, versionSize, new Color(63, 63, 63));
      font.drawTextTopLeft(version, versionX, versionY, versionSize, Color.WHITE);
      panelWidth = padding * 2.0F + textWidth;
      panelHeight = font.getFontHeight(nameSize) + padding * 2.0F;
   }

   private static void drawClassicBackground(float x, float y, float width, float height, float radius) {
      long vg = NanoVgCleanup.nvgContextHandle;
      try (NVGColor background = NVGColor.calloc()) {
         background.r(0.0F).g(0.0F).b(0.0F).a(100.0F / 255.0F);
         NanoVG.nvgBeginPath(vg);
         ContinuousCorners.rect(vg, x, y, width, height, radius);
         NanoVG.nvgFillColor(vg, background);
         NanoVG.nvgFill(vg);
         NanoVgPainter.closePath();
      }
      float shadowSize = 10.0F;
      try (NVGPaint paint = NVGPaint.calloc();
           NVGColor inner = NVGColor.calloc();
           NVGColor outer = NVGColor.calloc()) {
         inner.r(0.0F).g(0.0F).b(0.0F).a(80.0F / 255.0F);
         outer.r(0.0F).g(0.0F).b(0.0F).a(0.0F);
         NanoVG.nvgBoxGradient(vg, x, y, width, height, radius, shadowSize, inner, outer, paint);
         NanoVG.nvgBeginPath(vg);
         NanoVG.nvgRect(vg, x - shadowSize, y - shadowSize, width + shadowSize * 2.0F, height + shadowSize * 2.0F);
         ContinuousCorners.rect(vg, x, y, width, height, radius);
         NanoVG.nvgPathWinding(vg, 2);
         NanoVG.nvgFillPaint(vg, paint);
         NanoVG.nvgFill(vg);
      }
   }

   private String getSubtitle() {
      if (subtitleContent.getValue() != 6) {
         subtitleFade = 1.0F;
         return getSubtitleText(subtitleContent.getValue());
      }
      long now = System.currentTimeMillis();
      if (now - lastSubtitleSwitch > 3000L && !fading) {
         previousSubtitle = getSubtitleText(subtitleIndex);
         subtitleIndex = subtitleIndex < 5 ? subtitleIndex + 1 : 1;
         if (!previousSubtitle.equals(getSubtitleText(subtitleIndex))) {
            fading = true;
            lastSubtitleSwitch = now;
         }
      }
      if (!fading) {
         return getSubtitleText(subtitleIndex);
      }

      long elapsed = now - lastSubtitleSwitch;
      if (elapsed < 300L) {
         subtitleFade = 1.0F - easeInOutCubic(elapsed / 300.0F);
         return previousSubtitle;
      }
      if (elapsed < 600L) {
         subtitleFade = easeInOutCubic((elapsed - 300L) / 300.0F);
         return getSubtitleText(subtitleIndex);
      }
      fading = false;
      subtitleFade = 1.0F;
      String subtitle = getSubtitleText(subtitleIndex);
      lastSubtitleSwitch = now;
      return subtitle;
   }

   private String getSubtitleText(int mode) {
      return switch (mode) {
         case 1 -> client.getFps() + " FPS";
         case 2 -> client.player != null ? client.player.getName().getString() : "Player";
         case 3 -> {
            long seconds = (System.currentTimeMillis() - startTime) / 1000L;
            if (seconds != playtimeSecond) {
               playtimeText = String.format("%02d:%02d:%02d", seconds / 3600L, seconds % 3600L / 60L, seconds % 60L);
               playtimeSecond = seconds;
            }
            yield playtimeText;
         }
         case 4 -> client.player != null
            ? client.player.getPlayerInfo().getLatency() + " ms" : "Ping";
         case 5, 6 -> getTagline();
         default -> "";
      };
   }

   private static float easeInOutCubic(float progress) {
      return progress < 0.5F ? 4.0F * progress * progress * progress
         : 1.0F - (float) Math.pow(-2.0F * progress + 2.0F, 3.0) / 2.0F;
   }

   private static String getTagline() {
      return "Southside Reborn";
   }
}
