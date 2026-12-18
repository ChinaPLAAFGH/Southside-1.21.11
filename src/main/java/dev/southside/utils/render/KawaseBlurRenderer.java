package dev.southside.utils.render;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.opengl.GlStateManager;
import dev.southside.utils.MinecraftInstance;
import java.util.ArrayList;
import java.util.List;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;

public class KawaseBlurRenderer implements MinecraftInstance {
   public static ShaderUtil kawaseDownShader = new ShaderUtil("kawaseDown");
   public static ShaderUtil kawaseUpShader = new ShaderUtil("kawaseUp");
   public static RenderTarget pingPongBuffer = new TextureTarget("Southside Kawase", 1, 1, false);
   public static int levelCount;
   public static final List<RenderTarget> framebuffers = new ArrayList<>();

   public static void setAlphaThreshold(float thresholdPercent) {
      GL11.glAlphaFunc(516, (float)((double)thresholdPercent * 0.01));
   }

   public static boolean needsResize(RenderTarget framebuffer) {
      return (framebuffer == null || framebuffer.width != client.getWindow().getScreenWidth() || framebuffer.height != client.getWindow().getScreenHeight());
   }

   public static void enableBlendState() {
      GL11.glDisable(3008);
      GL11.glEnable(3042);
      GL11.glBlendFunc(770, 771);
   }

   public static void runKawasePass(RenderTarget target, int sourceTexture, ShaderUtil shader, float offset) {
      OpenGlTargets.clear(target);
      dev.southside.utils.render.OpenGlTargets.bind(target, false);
      shader.init();
      GlStateManager._bindTexture(sourceTexture);
      if (shader == kawaseUpShader) {
         shader.setUniformf("Radius", offset);
      }

      shader.setUniformf("offset", offset, offset);
      shader.setUniformi("inTexture", 0);
      shader.setUniformi("check", 0);
      shader.setUniformf("halfpixel", 1.0F / (float)target.width, 1.0F / (float)target.height);
      shader.setUniformf("iResolution", (float)target.width, (float)target.height);
      ShaderUtil.drawQuads();
      shader.unload();
   }

   public static void buildChain(float levels) {
      for (RenderTarget framebuffer : framebuffers) {
         framebuffer.destroyBuffers();
      }

      framebuffers.clear();
      framebuffers.add(pingPongBuffer = buildChain(null));

      for (int level = 1; (float)level <= levels; level++) {
         TextureTarget levelBuffer = new TextureTarget("Southside Kawase", 
            (int)(client.getWindow().getScreenWidth() / Math.pow(2.0, level)),
            (int)(client.getWindow().getScreenWidth() / Math.pow(2.0, level)),
            false
         );
         GlStateManager._bindTexture(OpenGlTargets.colorTexture(levelBuffer));
         GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
         GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
         GL11.glTexParameteri(3553, 10242, 33648);
         GL11.glTexParameteri(3553, 10243, 33648);
         GlStateManager._bindTexture(0);
         framebuffers.add(levelBuffer);
      }
   }

   public static RenderTarget resizeFramebuffer(RenderTarget framebuffer, boolean useDepth) {
      if (needsResize(framebuffer) && client.getWindow().getScreenWidth() != 0 && client.getWindow().getScreenHeight() != 0) {
         if (framebuffer != null) {
            framebuffer.destroyBuffers();
         }

         return new TextureTarget("Southside Kawase", client.getWindow().getScreenWidth(), client.getWindow().getScreenHeight(), useDepth);
      } else {
         return framebuffer;
      }
   }

   public static RenderTarget buildChain(RenderTarget framebuffer) {
      return resizeFramebuffer(framebuffer, false);
   }

   public static void drawBlur(float x, float y, float width, float height, int maskTexture, int iterations, float offset) {
      if (client.getWindow().getScreenWidth() != 0
         && client.getWindow().getScreenHeight() != 0
         && (
            levelCount != iterations
               || pingPongBuffer.width != client.getWindow().getScreenWidth()
               || pingPongBuffer.height != client.getWindow().getScreenHeight()
         )) {
         buildChain((float)iterations);
         levelCount = iterations;
      }

      int scissorX = (int)((double)x * client.getWindow().getGuiScale());
      int scissorY = (int)(
         (double)((int)((double)client.getWindow().getScreenHeight() - (double)height * client.getWindow().getGuiScale()))
            - (double)y * client.getWindow().getGuiScale()
      );

      try {
         runKawasePass(framebuffers.get(1), OpenGlTargets.colorTexture(client.getMainRenderTarget()), kawaseDownShader, offset);
      } catch (IndexOutOfBoundsException ignored) {
      }

      GL11.glPushMatrix();
      GL11.glEnable(3089);
      GL11.glScissor(scissorX, scissorY, (int)((double)width * client.getWindow().getGuiScale()), (int)((double)height * client.getWindow().getGuiScale()));
      RenderTarget framebuffer = framebuffers.get(0);
      OpenGlTargets.clear(framebuffer);
      dev.southside.utils.render.OpenGlTargets.bind(framebuffer, false);
      kawaseUpShader.init();
      kawaseUpShader.setUniformf("offset", offset, offset);
      kawaseUpShader.setUniformi("inTexture", 0);
      kawaseUpShader.setUniformi("check", 1);
      kawaseUpShader.setUniformf("Radius", offset);
      kawaseUpShader.setUniformi("textureToCheck", 16);
      kawaseUpShader.setUniformf("halfpixel", 1.0F / (float)framebuffer.width, 1.0F / (float)framebuffer.height);
      kawaseUpShader.setUniformf("iResolution", (float)framebuffer.width, (float)framebuffer.height);
      GL13.glActiveTexture(34000);
      GlStateManager._bindTexture(maskTexture);
      GL13.glActiveTexture(33984);
      GlStateManager._bindTexture(OpenGlTargets.colorTexture(framebuffers.get(1)));
      ShaderUtil.drawQuads();
      kawaseUpShader.unload();
      GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
      GlStateManager._disableBlend();
      GlStateManager._bindTexture(0);
      GL11.glDisable(3089);
      GL11.glPopMatrix();
      GL11.glPushMatrix();
      GL11.glEnable(3089);
      GL11.glScissor(scissorX, scissorY, (int)((double)width * client.getWindow().getGuiScale()), (int)((double)height * client.getWindow().getGuiScale()));
      dev.southside.utils.render.OpenGlTargets.bind(client.getMainRenderTarget(), true);
      GlStateManager._bindTexture(OpenGlTargets.colorTexture(framebuffers.get(0)));
      setAlphaThreshold(0.0F);
      enableBlendState();
      ShaderUtil.drawQuads();
      GlStateManager._bindTexture(0);
      GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
      GlStateManager._disableBlend();
      GlStateManager._bindTexture(0);
      GL11.glDisable(3089);
      GL11.glPopMatrix();
   }
}
