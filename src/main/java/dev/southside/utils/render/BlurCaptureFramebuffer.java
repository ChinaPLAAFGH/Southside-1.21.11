package dev.southside.utils.render;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.opengl.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL30C;

public class BlurCaptureFramebuffer extends OpenGlFramebuffer {
   public static final BlurCaptureFramebuffer captureBuffer = new BlurCaptureFramebuffer();
   public static final List<BlurCaptureFramebuffer> writeStack = new ArrayList<>();
   public int depthStencilRenderbuffer;
   public boolean active;

   @Override
   public void unbindWrite() {
      super.unbindWrite();
      if (this.active) {
         this.active = false;
         writeStack.remove(this);
      }
   }

   @Override
   public void bindWrite(boolean setViewport) {
      super.bindWrite(setViewport);
      if (!this.active) {
         writeStack.add(this);
         this.active = true;
      }
   }

   public BlurCaptureFramebuffer() {
      super(true);
      this.setClearColor(1.0F, 1.0F, 1.0F, 0.0F);
   }

   public static void capture(Runnable draw) {
      capture(Minecraft.getInstance().getMainRenderTarget(), draw);
   }

   public static boolean isCapturing() {
      return !writeStack.isEmpty();
   }

   public static void capture(RenderTarget framebuffer, Runnable draw) {
      RenderSystem.assertOnRenderThread();
      BlurCaptureFramebuffer buffer = captureBuffer;
      buffer.resize(framebuffer.width, framebuffer.height);
      copyAttachments(framebuffer, buffer, GL30.GL_COLOR_BUFFER_BIT | GL30.GL_DEPTH_BUFFER_BIT | GL30.GL_STENCIL_BUFFER_BIT);
      dev.southside.utils.render.OpenGlTargets.bind(buffer, true);
      draw.run();
      buffer.unbindWrite();
      copyAttachments(buffer, framebuffer, GL30.GL_COLOR_BUFFER_BIT | GL30.GL_STENCIL_BUFFER_BIT);
      buffer.clear();
      dev.southside.utils.render.OpenGlTargets.bind(framebuffer, false);
   }

   private static void copyAttachments(RenderTarget source, RenderTarget destination, int mask) {
      GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, dev.southside.utils.render.OpenGlTargets.framebuffer(source));
      GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, dev.southside.utils.render.OpenGlTargets.framebuffer(destination));
      GL30C.glBlitFramebuffer(
         0, 0, source.width, source.height,
         0, 0, destination.width, destination.height,
         mask, GL30.GL_NEAREST
      );
   }

   @Override
   public void createBuffers(int width, int height) {
      RenderSystem.assertOnRenderThread();
      int maxTextureSize = RenderSystem.getDevice().getMaxTextureSize();
      if (width > 0 && width <= maxTextureSize && height > 0 && height <= maxTextureSize) {
         this.viewWidth = width;
         this.viewHeight = height;
         this.width = width;
         this.height = height;
         this.frameBufferId = GlStateManager.glGenFramebuffers();
         GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, this.frameBufferId);
         this.colorTextureId = GlStateManager._genTexture();
         GlStateManager._bindTexture(this.colorTextureId);
         GlStateManager._texParameter(GL30.GL_TEXTURE_2D, GL30.GL_TEXTURE_MIN_FILTER, GL30.GL_LINEAR);
         GlStateManager._texParameter(GL30.GL_TEXTURE_2D, GL30.GL_TEXTURE_MAG_FILTER, GL30.GL_LINEAR);
         GlStateManager._texImage2D(GL30.GL_TEXTURE_2D, 0, GL30.GL_RGBA8, width, height, 0, GL30.GL_RGBA, GL30.GL_UNSIGNED_BYTE, null);
         GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL30.GL_TEXTURE_2D, this.colorTextureId, 0);
         this.depthStencilRenderbuffer = org.lwjgl.opengl.GL30C.glGenRenderbuffers();
         org.lwjgl.opengl.GL30C.glBindRenderbuffer(GL30.GL_RENDERBUFFER, this.depthStencilRenderbuffer);
         GL30.glRenderbufferStorage(GL30.GL_RENDERBUFFER, GL30.GL_DEPTH24_STENCIL8, width, height);
         GL30.glFramebufferRenderbuffer(GL30.GL_FRAMEBUFFER, GL30.GL_DEPTH_STENCIL_ATTACHMENT, GL30.GL_RENDERBUFFER, this.depthStencilRenderbuffer);
         org.lwjgl.opengl.GL30C.glBindRenderbuffer(GL30.GL_RENDERBUFFER, 0);
         this.checkStatus();
         this.clear();
         this.unbindRead();
      } else {
         throw new IllegalArgumentException("Window " + width + "x" + height + " size out of bounds (max. size: " + maxTextureSize + ")");
      }
   }

   @Override
   public void destroyBuffers() {
      RenderSystem.assertOnRenderThread();
      this.unbindRead();
      this.unbindWrite();
      if (this.frameBufferId > -1) {
         GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, 0);
         GlStateManager._glDeleteFramebuffers(this.frameBufferId);
         this.frameBufferId = -1;
      }

      if (this.depthStencilRenderbuffer > -1) {
         org.lwjgl.opengl.GL30C.glDeleteRenderbuffers(this.depthStencilRenderbuffer);
         this.depthStencilRenderbuffer = -1;
      }

      if (this.colorTextureId > -1) {
         GlStateManager._deleteTexture(this.colorTextureId);
         this.colorTextureId = -1;
      }

      this.width = -1;
      this.height = -1;
   }
}
