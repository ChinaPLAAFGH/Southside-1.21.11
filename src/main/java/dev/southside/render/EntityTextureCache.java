package dev.southside.render;

import dev.southside.orbit.EventHandler;
import dev.southside.event.events.Render3DEvent;
import dev.southside.render.nanovg.ContinuousCorners;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import org.lwjgl.nanovg.NVGPaint;
import org.lwjgl.nanovg.NanoVG;
import org.lwjgl.nanovg.NanoVGGL3;

public class EntityTextureCache {
   public static LivingEntity cachedEntity;
   public static LivingEntity targetEntity;
   public static int textureHandle = -1;

   public static void drawEntityTexture(long context, Identifier textureId, float x, float y, float width, float height, float cornerRadius) {
      Minecraft minecraftClient = Minecraft.getInstance();
      if (textureId != null && minecraftClient.getTextureManager().getTexture(textureId) != null) {
         int glTextureId = dev.southside.utils.render.OpenGlTargets.textureId(minecraftClient.getTextureManager().getTexture(textureId).getTexture());
         if (textureHandle == -1) {
            textureHandle = NanoVGGL3.nvglCreateImageFromHandle(context, glTextureId, (int)width, -((int)height), 0);
         } else {
            float effectiveRadius = cornerRadius - 1.0F;
            int imageHandle = textureHandle;
            NanoVG.nvgImageSize(context, imageHandle, new int[]{(int)width}, new int[]{-((int)height)});
            NVGPaint paint = NVGPaint.calloc();
            float textureScale = 8.0F;
            float patternY = y - height / 4.0F * textureScale / 2.0F + 0.1F;
            float patternWidth = width * textureScale;
            float patternHeight = height * textureScale;
            NanoVG.nvgImagePattern(context, x - width / 4.0F * textureScale / 2.0F, patternY, patternWidth, patternHeight, 0.0F, imageHandle, 1.0F, paint);
            NanoVG.nvgBeginPath(context);
            ContinuousCorners.rect(context, x, y, width, height, effectiveRadius);
            NanoVG.nvgFillPaint(context, paint);
            NanoVG.nvgFill(context);
            NanoVG.nvgClosePath(context);
            NanoVG.nvgImagePattern(context, x - width * 3.25F * textureScale / 2.0F, patternY, patternWidth, patternHeight, 0.0F, imageHandle, 1.0F, paint);
            NanoVG.nvgBeginPath(context);
            ContinuousCorners.rect(context, x, y - 0.1F, width, height, effectiveRadius);
            NanoVG.nvgFillPaint(context, paint);
            NanoVG.nvgFill(context);
            NanoVG.nvgClosePath(context);
            paint.free();
         }
      }
   }

   public static void setTargetEntity(LivingEntity entity) {
      targetEntity = entity;
   }

   public static LivingEntity getCachedEntity() {
      return cachedEntity;
   }

   @EventHandler
   public void onRender3D(Render3DEvent render3DEvent) {
      if (targetEntity != null) {
         if (cachedEntity != targetEntity) {
            textureHandle = -1;
            cachedEntity = targetEntity;
         }
      } else {
         textureHandle = -1;
      }
   }

   public static LivingEntity getTargetEntity() {
      return targetEntity;
   }
}
