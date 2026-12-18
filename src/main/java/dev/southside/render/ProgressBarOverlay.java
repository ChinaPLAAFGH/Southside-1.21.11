package dev.southside.render;

import cc.polyfrost.oneconfig.config.options.impl.Dropdown;
import dev.southside.orbit.EventHandler;
import dev.southside.event.events.Render2DEvent;
import dev.southside.gui.animation.AnimatedFloat;
import dev.southside.module.impl.client.ClientSettings;
import dev.southside.render.nanovg.NanoVgCleanup;
import dev.southside.render.nanovg.NanoVgFontRenderer;
import dev.southside.render.nanovg.NanoVgPainter;
import dev.southside.utils.MinecraftInstance;
import java.awt.Color;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.nanovg.NVGColor;
import org.lwjgl.nanovg.NVGPaint;
import org.lwjgl.nanovg.NanoVG;

public class ProgressBarOverlay implements MinecraftInstance {
   private static final float PANEL_WIDTH = 200.0F;
   private static final float PANEL_PADDING = 10.0F;
   private static final float BAR_HEIGHT = 4.0F;
   private static final float LABEL_FONT_SIZE = 13.0F;
   private static final float PERCENT_FONT_SIZE = 11.0F;
   private static final float ENTRY_HEIGHT = 20.0F;
   private static final float ENTRY_GAP = 8.0F;
   private static final int CLASSIC_MIN_WIDTH = 120;
   private static final int CLASSIC_BAR_HEIGHT = 2;
   private static final int CLASSIC_ENTRY_SPACING = 20;
   private static final long FADE_IN_MILLIS = 300L;
   private static final long COMPLETION_HOLD_MILLIS = 800L;
   private static final long FADE_OUT_MILLIS = 400L;
   private static final Color BACKGROUND_COLOR = new Color(0, 0, 0, 180);
   private static final Color TRACK_COLOR = new Color(255, 255, 255, 30);
   private static final Color FILL_COLOR = new Color(255, 255, 255, 220);
   private static final Color LABEL_COLOR = new Color(255, 255, 255, 240);
   private static final Color PERCENT_COLOR = new Color(180, 180, 180);

   private final LinkedHashMap<Long, ProgressTask> tasks = new LinkedHashMap<>();
   private final AnimatedFloat listHeightAnimation = new AnimatedFloat(4.0F, 0.0F);
   private final AnimatedFloat globalAlphaAnimation = new AnimatedFloat(5.0F, 0.0F);
   private long nextTaskId;
   private boolean hadActiveTasks;

   public synchronized ProgressHandle show(int totalSteps, @Nullable String label) {
      ProgressTask task = new ProgressTask(++this.nextTaskId, Math.max(1, totalSteps), label);
      this.tasks.put(task.id, task);
      return new ProgressHandle(task.id);
   }

   public ProgressHandle show(int totalSteps) {
      return this.show(totalSteps, null);
   }

   public synchronized void clearAll() {
      this.tasks.clear();
   }

   public synchronized boolean hasActiveTasks() {
      this.pruneExpired();
      return !this.tasks.isEmpty();
   }

   private synchronized void pruneExpired() {
      if (!this.tasks.isEmpty()) {
         long nowMillis = System.currentTimeMillis();
         this.tasks.values().removeIf(task ->
            task.finishTime > 0L && nowMillis - task.finishTime >= COMPLETION_HOLD_MILLIS + FADE_OUT_MILLIS
         );
      }
   }

   private synchronized void dismissTask(long taskId) {
      this.tasks.remove(taskId);
   }

   private synchronized void incrementTask(long taskId) {
      ProgressTask task = this.tasks.get(taskId);
      if (task != null) {
         this.setTaskProgress(taskId, task.currentStep + 1);
      }
   }

   private synchronized void setTaskProgress(long taskId, int currentStep) {
      ProgressTask task = this.tasks.get(taskId);
      if (task != null) {
         task.currentStep = Mth.clamp(currentStep, 0, task.totalSteps);
         task.finishTime = task.currentStep >= task.totalSteps ? System.currentTimeMillis() : -1L;
      }
   }

   private synchronized void completeTask(long taskId) {
      ProgressTask task = this.tasks.get(taskId);
      if (task != null) {
         task.currentStep = task.totalSteps;
         task.finishTime = System.currentTimeMillis();
      }
   }

   private synchronized boolean isTaskTracked(long taskId) {
      this.pruneExpired();
      return this.tasks.containsKey(taskId);
   }

   private synchronized List<ProgressRenderEntry> collectRenderEntries() {
      this.pruneExpired();
      if (tasks.isEmpty()) return List.of();
      List<ProgressRenderEntry> entries = new ArrayList<>(tasks.size());
      int index = 0;
      long nowMillis = System.currentTimeMillis();

      for (ProgressTask task : this.tasks.values()) {
         float alpha = 1.0F;
         long timeSinceCreated = nowMillis - task.createdTime;
         if (timeSinceCreated < FADE_IN_MILLIS) {
            alpha = Mth.clamp((float)timeSinceCreated / (float)FADE_IN_MILLIS, 0.0F, 1.0F);
         }
         if (task.finishTime > 0L) {
            long timeSinceFinished = nowMillis - task.finishTime;
            if (timeSinceFinished > COMPLETION_HOLD_MILLIS) {
               alpha = Mth.clamp(
                  1.0F - (float)(timeSinceFinished - COMPLETION_HOLD_MILLIS) / (float)FADE_OUT_MILLIS, 0.0F, 1.0F
               );
            }
         }
         entries.add(new ProgressRenderEntry(
            task.id, task.totalSteps, task.currentStep, task.label, task.text, task.hasLabel, index, alpha
         ));
         index++;
      }
      return entries;
   }

   @EventHandler
   public void onGameRendererRender(Render2DEvent event) {
      List<ProgressRenderEntry> entries = this.collectRenderEntries();
      boolean hasEntries = !entries.isEmpty();
      if (hasEntries && !this.hadActiveTasks) {
         this.globalAlphaAnimation.setTarget(1.0F);
      } else if (!hasEntries && this.hadActiveTasks) {
         this.globalAlphaAnimation.setTarget(0.0F);
      }

      this.hadActiveTasks = hasEntries;
      float globalAlpha = this.globalAlphaAnimation.getValue();
      if (globalAlpha <= 0.01F && !hasEntries) {
         return;
      }
      Dropdown style = ClientSettings.progressBarStyle;
      if (style.options[style.getValue()].equalsIgnoreCase("Classic")) {
         this.renderClassic(event.getDrawContext(), entries, globalAlpha);
      } else {
         this.renderModern(entries, globalAlpha);
      }
   }

   private void renderClassic(GuiGraphics context, List<ProgressRenderEntry> entries, float globalAlpha) {
      Font textRenderer = client.font;
      int scaledWidth = client.getWindow().getGuiScaledWidth();
      int scaledHeight = client.getWindow().getGuiScaledHeight();
      for (ProgressRenderEntry entry : entries) {
         float alpha = globalAlpha * entry.alpha;
         if (alpha <= 0.01F) {
            continue;
         }

         int labelWidth = entry.hasLabel ? textRenderer.width(entry.text) : 0;
         int barWidth = Math.max(CLASSIC_MIN_WIDTH, labelWidth);
         int x = (scaledWidth - barWidth) / 2;
         int barY = scaledHeight / 2 + ClientSettings.progressBarOffset.getValue().intValue() + entry.index * CLASSIC_ENTRY_SPACING;
         float progress = entry.progress();
         String percentageText = (int)(progress * 100.0F) + "%";
         int percentageWidth = textRenderer.width(percentageText);
         int labelY = barY - 12;
         if (entry.hasLabel) {
            context.drawString(textRenderer, entry.text, x, labelY, multiplyAlpha(-1, alpha), false);
         }
         context.drawString(textRenderer, percentageText, x + barWidth - percentageWidth, labelY, multiplyAlpha(-3355444, alpha), false);
         drawClassicBar(context, progress, x, barY, barWidth, alpha);
      }
   }

   private static void drawClassicBar(GuiGraphics context, float progress, int x, int y, int width, float alpha) {
      int fillWidth = (int)Math.ceil(width * progress);
      int borderColor = multiplyAlpha(1627389951, alpha);
      int fillColor = multiplyAlpha(-11552513, alpha);
      context.fill(x - 1, y - 1, x + width + 1, y, borderColor);
      context.fill(x - 1, y + CLASSIC_BAR_HEIGHT, x + width + 1, y + CLASSIC_BAR_HEIGHT + 1, borderColor);
      context.fill(x - 1, y, x, y + CLASSIC_BAR_HEIGHT, borderColor);
      context.fill(x + width, y, x + width + 1, y + CLASSIC_BAR_HEIGHT, borderColor);
      if (fillWidth > 0) {
         context.fill(x, y, x + fillWidth, y + CLASSIC_BAR_HEIGHT, fillColor);
      }
   }

   private void renderModern(List<ProgressRenderEntry> entries, float globalAlpha) {
      int scaledWidth = client.getWindow().getGuiScaledWidth();
      int scaledHeight = client.getWindow().getGuiScaledHeight();
      int entryCount = entries.size();
      float targetHeight = entryCount > 0
         ? PANEL_PADDING + (float)entryCount * ENTRY_HEIGHT + (float)(entryCount - 1) * ENTRY_GAP + PANEL_PADDING
         : 0.0F;
      this.listHeightAnimation.setTarget(targetHeight);
      float panelHeight = this.listHeightAnimation.getValue();
      if (panelHeight < 1.0F) {
         return;
      }

      float panelX = ((float)scaledWidth - PANEL_WIDTH) / 2.0F;
      float verticalOffset = ClientSettings.progressBarOffset.getValue().floatValue();
      float panelY = (float)scaledHeight / 2.0F + verticalOffset;
      final float drawY = panelY + (1.0F - globalAlpha) * 8.0F;
      cc.polyfrost.oneconfig.renderer.NanoVGHelper.INSTANCE.setupAndDraw(true, context -> {
         drawPanelBackground(panelX, drawY, panelHeight, globalAlpha);
         for (ProgressRenderEntry entry : entries) {
            float alpha = globalAlpha * entry.alpha;
            if (alpha <= 0.01F) continue;
            float entryY = drawY + PANEL_PADDING + entry.index * (ENTRY_HEIGHT + ENTRY_GAP);
            drawModernEntry(entry, panelX, entryY, alpha);
         }
      });
   }

   private static void drawPanelBackground(float x, float y, float height, float alpha) {
      float edgeSize = 8.0F;
      long context = NanoVgCleanup.nvgContextHandle;
      try (var stack = org.lwjgl.system.MemoryStack.stackPush()) {
         NVGPaint shadowPaint = NVGPaint.malloc(stack);
         NVGColor innerShadowColor = NVGColor.malloc(stack), outerShadowColor = NVGColor.malloc(stack);
         setColor(innerShadowColor, new Color(0, 0, 0, (int)(40.0F * alpha)));
         setColor(outerShadowColor, new Color(0, 0, 0, 0));
         NanoVG.nvgBoxGradient(context, x, y, PANEL_WIDTH, height, 0.0F, edgeSize, innerShadowColor, outerShadowColor, shadowPaint);
         NanoVG.nvgBeginPath(context);
         NanoVG.nvgRect(context, x - edgeSize, y - edgeSize, PANEL_WIDTH + edgeSize * 2.0F, height + edgeSize * 2.0F);
         NanoVG.nvgRect(context, x, y, PANEL_WIDTH, height);
         NanoVG.nvgPathWinding(context, NanoVG.NVG_HOLE);
         NanoVG.nvgFillPaint(context, shadowPaint);
         NanoVG.nvgFill(context);
      }
      fillRect(x, y, PANEL_WIDTH, height, multiplyAlpha(BACKGROUND_COLOR, alpha));
   }

   private static void drawModernEntry(ProgressRenderEntry entry, float x, float y, float alpha) {
      NanoVgFontRenderer font = FontManager.defaultFont;
      float progress = entry.progress();
      int percentage = (int)(progress * 100.0F);
      float contentX = x + PANEL_PADDING;
      float barWidth = PANEL_WIDTH - 2.0F * PANEL_PADDING;
      if (entry.hasLabel) {
         font.drawTextLeftAligned(entry.label, contentX, y, LABEL_FONT_SIZE, multiplyAlpha(LABEL_COLOR, alpha));
      }

      String percentageText = percentage + "%";
      float percentageWidth = font.getTextWidth(percentageText, PERCENT_FONT_SIZE);
      Color percentageColor = percentage >= 100 ? Color.WHITE : PERCENT_COLOR;
      font.drawTextLeftAligned(
         percentageText, contentX + barWidth - percentageWidth, y + 1.0F, PERCENT_FONT_SIZE, multiplyAlpha(percentageColor, alpha)
      );
      float barY = y + ENTRY_HEIGHT - BAR_HEIGHT;
      fillRect(contentX, barY, barWidth, BAR_HEIGHT, multiplyAlpha(TRACK_COLOR, alpha));
      float fillWidth = barWidth * progress;
      if (fillWidth > 0.5F) {
         fillRect(contentX, barY, fillWidth, BAR_HEIGHT, multiplyAlpha(FILL_COLOR, alpha));
      }
   }

   private static void fillRect(float x, float y, float width, float height, Color color) {
      long context = NanoVgCleanup.nvgContextHandle;
      NanoVG.nvgBeginPath(context);
      NanoVG.nvgRect(context, x, y, width, height);
      try (NVGColor nvgColor = NVGColor.calloc()) {
         setColor(nvgColor, color);
         NanoVG.nvgFillColor(context, nvgColor);
      }
      NanoVG.nvgFill(context);
      NanoVgPainter.closePath();
   }

   private static void setColor(NVGColor target, Color color) {
      target.r((float)color.getRed() / 255.0F)
         .g((float)color.getGreen() / 255.0F)
         .b((float)color.getBlue() / 255.0F)
         .a((float)color.getAlpha() / 255.0F);
   }

   private static Color multiplyAlpha(Color color, float multiplier) {
      int alpha = Mth.clamp((int)((float)color.getAlpha() * multiplier), 0, 255);
      return new Color(color.getRed(), color.getGreen(), color.getBlue(), alpha);
   }

   private static int multiplyAlpha(int argb, float multiplier) {
      int alpha = Mth.clamp((int)((float)(argb >> 24 & 0xFF) * multiplier), 0, 255);
      return alpha << 24 | argb & 0xFFFFFF;
   }

   public final class ProgressHandle {
      private final long id;

      private ProgressHandle(long id) {
         this.id = id;
      }

      public void increment() {
         ProgressBarOverlay.this.incrementTask(this.id);
      }

      public void update(int currentStep) {
         ProgressBarOverlay.this.setTaskProgress(this.id, currentStep);
      }

      public void complete() {
         ProgressBarOverlay.this.completeTask(this.id);
      }

      public boolean isActive() {
         return ProgressBarOverlay.this.isTaskTracked(this.id);
      }

      public void cancel() {
         ProgressBarOverlay.this.dismissTask(this.id);
      }
   }

   private record ProgressRenderEntry(long id, int totalSteps, int currentStep, String label, Component text, boolean hasLabel, int index, float alpha) {
      float progress() {
         float ratio = this.totalSteps <= 0 ? 0.0F : (float)this.currentStep / this.totalSteps;
         return Mth.clamp(ratio, 0.0F, 1.0F);
      }
   }

   private static final class ProgressTask {
      private final long id;
      private final int totalSteps;
      private int currentStep;
      private final String label;
      private final Component text;
      private final boolean hasLabel;
      private final long createdTime;
      private long finishTime;

      private ProgressTask(long id, int totalSteps, @Nullable String label) {
         this.id = id;
         this.totalSteps = totalSteps;
         this.currentStep = 0;
         this.createdTime = System.currentTimeMillis();
         this.finishTime = -1L;
         if (label != null && !label.isBlank()) {
            this.label = label.trim();
            this.text = Component.literal(this.label);
            this.hasLabel = true;
         } else {
            this.label = "";
            this.text = Component.empty();
            this.hasLabel = false;
         }
      }
   }
}
