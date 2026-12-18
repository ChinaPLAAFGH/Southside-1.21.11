package dev.southside.module.impl.render;

import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.utils.text.NameProtectManager;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.Font.DisplayMode;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.FormattedCharSink;
import net.minecraft.world.phys.Vec3;

public class LineBreakFormatter extends Module {
   // The visual sequence already reflects language and glyph order. Weak identity keys
   // allow labels to disappear with their entities, even when their text changes rapidly.
   private final transient Cache<FormattedCharSequence, List<FormattedCharSequence>> splitCache =
      CacheBuilder.newBuilder().weakKeys().maximumSize(256).build();
   private transient long rulesRevision;

   public LineBreakFormatter() {
      // Retain the module key used by existing configurations.
      super(Category.Render, "LineBreakFormattor", "Render nametags that contain literal \\n on multiple lines.");
   }

   public boolean renderNameLabel(EntityRenderState state, Component text, PoseStack matrices, net.minecraft.client.renderer.SubmitNodeCollector collector, int light) {
      if (!this.isEnabled() || text == null || state == null) {
         return false;
      }
      EntityRenderDispatcher dispatcher = Module.minecraftClient.getEntityRenderDispatcher();
      if (dispatcher == null || Module.minecraftClient.font == null || Module.minecraftClient.options == null) {
         return false;
      }
      if (state.distanceToCameraSq > 4096.0) {
         return false;
      }
      Vec3 labelPosition = state.nameTagAttachment;
      if (labelPosition == null) {
         return false;
      }

      List<FormattedCharSequence> lines = linesFor(text.getVisualOrderText());
      if (lines.isEmpty()) {
         return false;
      }
      boolean sneaking = state.isDiscrete;
      Font textRenderer = Module.minecraftClient.font;
      float verticalOffset = "deadmau5".equals(text.getString()) ? -10.0F : 0.0F;
      float lineSpacing = 11.0F;
      float lineY = verticalOffset - (float)(lines.size() - 1) * lineSpacing / 2.0F;

      matrices.pushPose();
      try {
         matrices.translate(labelPosition.x, labelPosition.y + 0.5, labelPosition.z);
         matrices.mulPose(Module.minecraftClient.gameRenderer.getMainCamera().rotation());
         matrices.scale(0.025F, -0.025F, 0.025F);
         
         float backgroundOpacity = Module.minecraftClient.options.getBackgroundOpacity(0.25F);
         int backgroundColor = (int)(backgroundOpacity * 255.0F) << 24;
         for (FormattedCharSequence line : lines) {
            drawNameLine(textRenderer, matrices, collector, line, sneaking, backgroundColor, light, lineY);
            lineY += lineSpacing;
         }
      } finally {
         matrices.popPose();
      }
      return true;
   }

   private static void drawNameLine(Font textRenderer, PoseStack matrices, net.minecraft.client.renderer.SubmitNodeCollector collector, FormattedCharSequence line, boolean sneaking, int backgroundColor, int light, float y) {
      float x = (float)(-textRenderer.width(line)) / 2.0F;
      DisplayMode layer = sneaking ? DisplayMode.SEE_THROUGH : DisplayMode.NORMAL;
      collector.submitText(matrices, x, y, line, false, layer, light, 0x20FFFFFF, backgroundColor, 0);
      if (!sneaking) {
         collector.submitText(matrices, x, y, line, false, DisplayMode.NORMAL, light, 0xFFFFFFFF, 0, 0);
      }
   }

   @Override
   public void onDisable() {
      splitCache.invalidateAll();
   }

   private List<FormattedCharSequence> linesFor(FormattedCharSequence text) {
      long revision = NameProtectManager.revision();
      if (rulesRevision != revision) {
         splitCache.invalidateAll();
         rulesRevision = revision;
      }
      List<FormattedCharSequence> lines = splitCache.getIfPresent(text);
      if (lines == null) {
         BreakProbe probe = new BreakProbe();
         text.accept(probe);
         if (probe.found) {
            LineSplitter splitter = new LineSplitter();
            text.accept(splitter);
            lines = splitter.finish();
         } else {
            lines = List.of(); // Fall through to vanilla without allocating a character per glyph.
         }
         splitCache.put(text, lines);
      }
      return lines;
   }

   private static final class BreakProbe implements FormattedCharSink {
      boolean backslash, found;

      @Override
      public boolean accept(int index, Style style, int codePoint) {
         found = backslash && codePoint == 'n';
         backslash = codePoint == '\\';
         return !found;
      }
   }

   private static FormattedCharSequence toOrderedText(List<StyledCharacter> characters) {
      List<StyledCharacter> snapshot = List.copyOf(characters);
      return visitor -> {
         int index = 0;
         for (StyledCharacter character : snapshot) {
            if (!visitor.accept(index++, character.style(), character.codePoint())) {
               return false;
            }
         }
         return true;
      };
   }

   private static final class LineSplitter implements FormattedCharSink {
      private final List<FormattedCharSequence> lines = new ArrayList<>();
      private final List<StyledCharacter> currentLine = new ArrayList<>();
      private StyledCharacter pendingBackslash;

      @Override
      public boolean accept(int index, Style style, int codePoint) {
         if (this.pendingBackslash != null) {
            if (codePoint == 'n') {
               this.lines.add(toOrderedText(this.currentLine));
               this.currentLine.clear();
               this.pendingBackslash = null;
               return true;
            }
            this.currentLine.add(this.pendingBackslash);
            this.pendingBackslash = null;
         }

         if (codePoint == '\\') {
            this.pendingBackslash = new StyledCharacter(style, codePoint);
         } else {
            this.currentLine.add(new StyledCharacter(style, codePoint));
         }
         return true;
      }

      private List<FormattedCharSequence> finish() {
         if (this.pendingBackslash != null) {
            this.currentLine.add(this.pendingBackslash);
         }
         this.lines.add(toOrderedText(this.currentLine));
         return this.lines;
      }
   }

   private record StyledCharacter(Style style, int codePoint) {
   }
}
