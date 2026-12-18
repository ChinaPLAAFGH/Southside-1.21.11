package dev.southside.gui.hud.targethud;

import com.mojang.blaze3d.textures.GpuTexture;
import dev.southside.render.nanovg.ContinuousCorners;
import dev.southside.utils.render.OpenGlTargets;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;
import org.lwjgl.nanovg.NVGPaint;
import org.lwjgl.nanovg.NanoVG;
import org.lwjgl.nanovg.NanoVGGL3;
import org.lwjgl.opengl.GL11C;

public final class TargetSkinRenderer {
   private int imageHandle;
   private GpuTexture cachedTexture;
   private long cachedContext;

   public void draw(long vg, AbstractClientPlayer player, float x, float y, float size, float radius) {
      Identifier skin = player.getSkin().body().texturePath();
      if (skin == null) {
         return;
      }
      AbstractTexture texture = Minecraft.getInstance().getTextureManager().getTexture(skin);
      if (texture == null) {
         return;
      }

      GpuTexture gpuTexture = texture.getTexture();
      if (gpuTexture.isClosed()) {
         return;
      }
      if (imageHandle == 0 || cachedTexture != gpuTexture || cachedContext != vg) {
         if (imageHandle != 0 && cachedContext == vg) {
            NanoVG.nvgDeleteImage(vg, imageHandle);
         }
         int textureId = OpenGlTargets.textureId(gpuTexture);
         useNearestFiltering(textureId);
         imageHandle = NanoVGGL3.nvglCreateImageFromHandle(vg, textureId,
            gpuTexture.getWidth(0), gpuTexture.getHeight(0), NanoVGGL3.NVG_IMAGE_NODELETE);
         cachedTexture = gpuTexture;
         cachedContext = vg;
      }
      if (imageHandle == 0) {
         return;
      }

      try (NVGPaint paint = NVGPaint.calloc()) {
         float textureScale = 8.0F;
         float patternY = y - size / 4.0F * textureScale / 2.0F + 0.1F;
         float patternSize = size * textureScale;
         NanoVG.nvgImagePattern(vg, x - size / 4.0F * textureScale / 2.0F, patternY,
            patternSize, patternSize, 0.0F, imageHandle, 1.0F, paint);
         drawLayer(vg, x, y, size, radius, paint);
         NanoVG.nvgImagePattern(vg, x - size * 3.25F * textureScale / 2.0F, patternY,
            patternSize, patternSize, 0.0F, imageHandle, 1.0F, paint);
         drawLayer(vg, x, y - 0.1F, size, radius, paint);
      }
   }

   private static void useNearestFiltering(int textureId) {
      // 1.21.11 keeps skin filtering in a separate sampler, which NanoVG unbinds.
      // Wrapping an external texture does not apply NVG_IMAGE_NEAREST, so set its
      // fallback filters directly. Minecraft's sampler still controls its own draws.
      int previousTexture = GL11C.glGetInteger(GL11C.GL_TEXTURE_BINDING_2D);
      try {
         GL11C.glBindTexture(GL11C.GL_TEXTURE_2D, textureId);
         GL11C.glTexParameteri(GL11C.GL_TEXTURE_2D, GL11C.GL_TEXTURE_MIN_FILTER, GL11C.GL_NEAREST);
         GL11C.glTexParameteri(GL11C.GL_TEXTURE_2D, GL11C.GL_TEXTURE_MAG_FILTER, GL11C.GL_NEAREST);
      } finally {
         GL11C.glBindTexture(GL11C.GL_TEXTURE_2D, previousTexture);
      }
   }

   private static void drawLayer(long vg, float x, float y, float size, float radius, NVGPaint paint) {
      NanoVG.nvgBeginPath(vg);
      ContinuousCorners.rect(vg, x, y, size, size, radius);
      NanoVG.nvgFillPaint(vg, paint);
      NanoVG.nvgFill(vg);
      NanoVG.nvgClosePath(vg);
   }
}
