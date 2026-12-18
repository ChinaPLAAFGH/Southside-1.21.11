package dev.southside.gui.hud;

import cc.polyfrost.oneconfig.hud.Hud;
import cc.polyfrost.oneconfig.libs.universal.UMatrixStack;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import cc.polyfrost.oneconfig.renderer.scissor.Scissor;
import cc.polyfrost.oneconfig.renderer.scissor.ScissorHelper;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.southside.gui.animation.AnimatedFloat;
import dev.southside.module.impl.render.PotionEffects;
import dev.southside.utils.MinecraftInstance;
import net.minecraft.core.Holder;
import net.minecraft.locale.Language;
import net.minecraft.world.effect.MobEffect;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffectUtil;

public class PotionHud extends Hud {
   private static final float WIDTH = 150.0F;
   private final Map<Holder<MobEffect>, StatusEffectEntry> effectRows = new HashMap<>();
   private final AnimatedFloat listHeight = new AnimatedFloat(4.0F, 200.0F);

   public PotionHud(float x, float y, float scale) {
      super(x, y, 1, scale);
   }

   @Override
   public void draw(GuiGraphics context, UMatrixStack matrixStack, float x, float y, float scale, boolean preview) {
      if (preview || client.player == null) {
         return;
      }
      Collection<MobEffectInstance> effects = client.player.getActiveEffects();
      if (effects.isEmpty() && (effectRows.isEmpty() || listHeight.getValue() < 1.0F)) {
         effectRows.clear();
         listHeight.setTarget(0.0F);
         return;
      }

      ScissorHelper scissors = ScissorHelper.INSTANCE;
      NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> renderEffects(vg, scissors, x, y, scale, effects));
      context.enableScissor((int) x, (int) y, (int) (x + WIDTH * scale), (int) (y + listHeight.getValue()));
      try {
         for (StatusEffectEntry entry : effectRows.values()) entry.drawIcon(context, x, y, scale);
      } finally {
         context.disableScissor();
      }
   }

   @Override
   public float getWidth(float scale, boolean preview) {
      return WIDTH * scale;
   }

   @Override
   public float getHeight(float scale, boolean preview) {
      return listHeight == null ? 37.5F * scale : listHeight.targetValue;
   }

   private void renderEffects(long vg, ScissorHelper scissors, float x, float y, float scale,
                              Collection<MobEffectInstance> effects) {
      boolean simple = PotionEffects.modeSetting.isMode("Simple");
      float spacing = (simple ? 46.0F : 37.5F) * scale;
      Scissor listClip = scissors.scissor(vg, x, y, WIDTH * scale, listHeight.getValue());
      try {
         float rowOffset = 0.0F;
         for (MobEffectInstance effect : effects) {
            var type = effect.getEffect();
            StatusEffectEntry entry = effectRows.get(type);
            if (entry == null) effectRows.put(type, entry = new StatusEffectEntry(effect));
            entry.effect = effect;
            entry.initialDuration = Math.max(entry.initialDuration, effect.getDuration());
            entry.active = true;
            entry.slideOffset.setTarget(rowOffset);
            entry.drawEntry(vg, x, y, scale, simple);
            rowOffset += spacing;
         }
         var it = effectRows.values().iterator();
         while (it.hasNext()) {
            var entry = it.next();
            if (!entry.active) {
               entry.slideOffset.setTarget(-75.0F * scale);
               if (entry.slideOffset.getValue() <= -30.0F * scale) { it.remove(); continue; }
               entry.drawEntry(vg, x, y, scale, simple);
            }
            entry.active = false;
         }
         listHeight.setTarget(rowOffset);
      } finally {
         scissors.resetScissor(vg, listClip);
      }
   }

   private static final class StatusEffectEntry {
      private final AnimatedFloat slideOffset = new AnimatedFloat(3.0F, 0.0F);
      private int initialDuration;
      private boolean active;
      private Language language;
      private int amplifier = -1, durationTicks = Integer.MIN_VALUE;
      private float tickRate;
      private String name, duration;
      private MobEffectInstance effect;

      private StatusEffectEntry(MobEffectInstance effect) {
         this.effect = effect;
         initialDuration = effect.getDuration();
      }

      private void drawEntry(long vg, float x, float listY, float scale, boolean simple) {
         if (slideOffset.getValue() < -30.0F * scale || MinecraftInstance.client.player == null) {
            return;
         }
         float rowY = slideOffset.getValue() + listY;
         NanoVGHelper renderer = NanoVGHelper.INSTANCE;
         Language locale = Language.getInstance();
         if (language != locale || amplifier != effect.getAmplifier()) {
            language = locale;
            amplifier = effect.getAmplifier();
            name = getDisplayName().getString();
            durationTicks = Integer.MIN_VALUE;
         }
         if (MinecraftInstance.client.level != null) {
            float rate = MinecraftInstance.client.level.tickRateManager().tickrate();
            if (tickRate != rate || durationTicks != effect.getDuration()) {
               tickRate = rate;
               durationTicks = effect.getDuration();
               duration = MobEffectUtil.formatDuration(effect, 1.0F, rate).getString();
            }
         }
         if (simple) {
            drawSimpleEntry(vg, renderer, x, rowY, scale, duration);
         } else {
            drawTimedEntry(vg, renderer, x, rowY, listY, scale, duration);
         }
      }

      private void drawTimedEntry(long vg, NanoVGHelper renderer, float x, float rowY,
                                  float listY, float scale, String duration) {
         float width = WIDTH * scale;
         float filledWidth = width * (durationFraction());
         float height = 36.5F * scale;
         int effectCount = MinecraftInstance.client.player.getActiveEffects().size();
         RowShape shape;
         if (effectCount == 1) {
            shape = RowShape.SINGLE;
         } else if (!(rowY + height >= listY + 35.5F * scale * effectCount)
                    && !(rowY <= listY + 35.5F * scale)) {
            shape = RowShape.MIDDLE;
         } else {
            shape = rowY + height <= listY + 35.5F * scale * effectCount ? RowShape.FIRST : RowShape.LAST;
         }

         ScissorHelper scissors = ScissorHelper.INSTANCE;
         if (filledWidth < width) {
            Scissor remainingClip = scissors.scissor(vg, x + filledWidth, rowY + scale, width - filledWidth, height);
            drawTimedLayer(vg, renderer, x, rowY, scale, duration, shape, 0x4D000000, -1);
            scissors.resetScissor(vg, remainingClip);
         }
         if (filledWidth > 0.0F) {
            Scissor filledClip = scissors.scissor(vg, x, rowY + scale, filledWidth, height);
            drawTimedLayer(vg, renderer, x, rowY, scale, duration, shape, 0x87FFFFFF, 0xFF000000);
            scissors.resetScissor(vg, filledClip);
         }
      }

      private void drawTimedLayer(long vg, NanoVGHelper renderer, float x, float rowY, float scale,
                                  String duration, RowShape shape, int backgroundColor, int textColor) {
         float width = WIDTH * scale;
         float height = 36.5F * scale;
         if (shape == RowShape.MIDDLE) {
            renderer.drawRect(vg, x, rowY + scale, width, height, backgroundColor);
         } else {
            float radius = 5.0F * scale;
            float topRadius = shape == RowShape.SINGLE || shape == RowShape.FIRST ? radius : 0.0F;
            float bottomRadius = shape == RowShape.SINGLE || shape == RowShape.LAST ? radius : 0.0F;
            renderer.drawRoundedRectVaried(vg, x, rowY + scale, width, height, backgroundColor,
               topRadius, topRadius, bottomRadius, bottomRadius);
         }
         renderer.drawText(vg, name, x + 32.5F * scale,
            rowY + 18.75F * scale, textColor, 11.25F * scale, Fonts.SEMIBOLD);
         if (duration != null) {
            float durationX = x + 147.5F * scale - renderer.getTextWidth(vg, duration, 8.75F * scale, Fonts.REGULAR);
            renderer.drawText(vg, duration, durationX, rowY + 31.25F * scale,
               textColor, 8.75F * scale, Fonts.REGULAR);
         }
      }

      private void drawSimpleEntry(long vg, NanoVGHelper renderer, float x, float rowY, float scale, String duration) {
         float width = WIDTH * scale;
         float height = 40.0F * scale;
         renderer.drawRect(vg, x, rowY + scale, width, height, 0xB4000000);
         float fontSize = 11.25F * scale;
         float textY = rowY + scale + height / 2.0F;
         renderer.drawText(vg, name, x + 32.5F * scale, textY, -1, fontSize, Fonts.SEMIBOLD);
         if (duration != null) {
            float durationWidth = renderer.getTextWidth(vg, duration, fontSize, Fonts.SEMIBOLD);
            renderer.drawText(vg, duration, x + width - durationWidth - 5.0F * scale, textY,
               0xFFB4B4B4, fontSize, Fonts.SEMIBOLD);
         }

         float barY = rowY + scale + height - 2.0F * scale;
         float barHeight = 2.0F * scale;
         float durationRatio = durationFraction();
         renderer.drawRect(vg, x, barY, width, barHeight, 0x1EFFFFFF);
         if (durationRatio > 0.0F) {
            renderer.drawRect(vg, x, barY, width * durationRatio, barHeight, 0xDCFFFFFF);
         }
      }

      private void drawIcon(GuiGraphics context, float x, float listY, float scale) {
         if (slideOffset.getValue() < -30.0F * scale) {
            return;
         }
         float rowY = slideOffset.getValue() + listY;
         var sprite = net.minecraft.client.gui.Gui.getMobEffectSprite(effect.getEffect());
         var matrices = context.pose();
         matrices.pushMatrix();
         matrices.translate(x, rowY);
         matrices.scale(scale * 1.25F, scale * 1.25F);
         context.blitSprite(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, sprite, 5, 5, 18, 18);
         matrices.popMatrix();
      }

      private float durationFraction() {
         return effect.isInfiniteDuration() ? 1.0F : Math.clamp((float)effect.getDuration() / Math.max(1, initialDuration), 0.0F, 1.0F);
      }

      private Component getDisplayName() {
         MutableComponent name = effect.getEffect().value().getDisplayName().copy();
         if (effect.getAmplifier() >= 1 && effect.getAmplifier() <= 9) {
            name.append(CommonComponents.SPACE).append(Component.translatable("enchantment.level." + (effect.getAmplifier() + 1)));
         }
         return name;
      }

      private enum RowShape {
         SINGLE, FIRST, MIDDLE, LAST
      }
   }
}
