package dev.southside.utils.render;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.opengl.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.southside.module.impl.client.Renders;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

public class MultisampleFramebuffer extends OpenGlFramebuffer {
   public static final int MAX_SAMPLES = GL30.glGetInteger(GL30.GL_MAX_SAMPLES);
   private static final Map<Integer, MultisampleFramebuffer> FRAMEBUFFERS = new HashMap<>();
   private static final List<MultisampleFramebuffer> ACTIVE_FRAMEBUFFERS = new ArrayList<>();
   public final int samples;
   public int colorRenderbuffer;
   public int depthRenderbuffer;
   public boolean active;
   private int sourceFramebufferId = -1;

   public static boolean hasActiveFramebuffers() {
      return !ACTIVE_FRAMEBUFFERS.isEmpty();
   }

   /** Keep GPU render passes on the same scoped target as the original raw GL draws. */
   public static int redirectFramebuffer(int framebuffer) {
      for (int i = ACTIVE_FRAMEBUFFERS.size() - 1; i >= 0; i--) {
         MultisampleFramebuffer active = ACTIVE_FRAMEBUFFERS.get(i);
         if (active.sourceFramebufferId == framebuffer) return active.frameBufferId;
      }
      return framebuffer;
   }

   public static void restoreActiveFramebuffer() {
      if (!ACTIVE_FRAMEBUFFERS.isEmpty()) {
         OpenGlTargets.bind(ACTIVE_FRAMEBUFFERS.getLast(), true);
      }
   }

   @Override
   public void createBuffers(int width, int height) {
      RenderSystem.assertOnRenderThread();
      int maxSize = RenderSystem.getDevice().getMaxTextureSize();
      if (width <= 0 || width > maxSize || height <= 0 || height > maxSize) {
         throw new IllegalArgumentException("Window " + width + "x" + height + " size out of bounds (max. size: " + maxSize + ")");
      }

      this.viewWidth = width;
      this.viewHeight = height;
      this.width = width;
      this.height = height;
      this.frameBufferId = GlStateManager.glGenFramebuffers();
      GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, this.frameBufferId);
      this.colorRenderbuffer = org.lwjgl.opengl.GL30C.glGenRenderbuffers();
      org.lwjgl.opengl.GL30C.glBindRenderbuffer(GL30.GL_RENDERBUFFER, this.colorRenderbuffer);
      GL30.glRenderbufferStorageMultisample(GL30.GL_RENDERBUFFER, this.samples, GL11.GL_RGBA8, width, height);
      org.lwjgl.opengl.GL30C.glBindRenderbuffer(GL30.GL_RENDERBUFFER, 0);
      this.depthRenderbuffer = org.lwjgl.opengl.GL30C.glGenRenderbuffers();
      org.lwjgl.opengl.GL30C.glBindRenderbuffer(GL30.GL_RENDERBUFFER, this.depthRenderbuffer);
      GL30.glRenderbufferStorageMultisample(GL30.GL_RENDERBUFFER, this.samples, GL11.GL_DEPTH_COMPONENT, width, height);
      org.lwjgl.opengl.GL30C.glBindRenderbuffer(GL30.GL_RENDERBUFFER, 0);
      GL30.glFramebufferRenderbuffer(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL30.GL_RENDERBUFFER, this.colorRenderbuffer);
      GL30.glFramebufferRenderbuffer(GL30.GL_FRAMEBUFFER, GL30.GL_DEPTH_ATTACHMENT, GL30.GL_RENDERBUFFER, this.depthRenderbuffer);
      this.colorTextureId = OpenGlTargets.colorTexture(Minecraft.getInstance().getMainRenderTarget());
      this.depthBufferId = OpenGlTargets.depthTexture(Minecraft.getInstance().getMainRenderTarget());
      this.checkStatus();
      this.clear();
      this.unbindRead();
   }

   public static void runWithMsaa(Runnable drawAction) {
      runWithMsaa(null, drawAction);
   }

   /** A dedicated buffer prevents small GUI layers from resizing the world MSAA target every frame. */
   public static void runWithMsaa(MultisampleFramebuffer buffer, Runnable drawAction) {
      try (var scope = new DrawScope()) {
         scope.prepare(buffer);
         drawAction.run();
         scope.resolve();
      }
   }

   /** A pass can collect CPU geometry without touching GL until its first actual draw. */
   static final class DrawScope implements AutoCloseable {
      private boolean started;
      private MultisampleFramebuffer multisample;

      void prepare(MultisampleFramebuffer preferred) {
         if (started) return;
         var target = Minecraft.getInstance().getMainRenderTarget();
         int samples = Integer.highestOneBit(Math.min(16, MAX_SAMPLES));
         bind(target, Renders.renders.msaa.getValue() && samples >= 2
            ? (preferred != null ? preferred : getOrCreate(samples)) : null);
      }

      private void bind(RenderTarget target, MultisampleFramebuffer buffer) {
         GlStateStack.push();
         started = true;
         multisample = buffer;
         if (buffer != null) buffer.copyFrom(target);
         else OpenGlTargets.bind(target, true);
      }

      void resolve() {
         if (multisample != null && multisample.active) multisample.copyToSource();
      }

      @Override public void close() {
         if (!started) return;
         try {
            if (multisample != null && multisample.active) {
               multisample.unbindWrite();
               multisample.sourceFramebufferId = -1;
               multisample.clear();
            }
         } finally {
            GlStateStack.pop();
         }
      }
   }

   @Override
   public void unbindWrite() {
      super.unbindWrite();
      if (this.active) {
         this.active = false;
         ACTIVE_FRAMEBUFFERS.remove(this);
      }
   }

   public MultisampleFramebuffer(int samples) {
      super(true);
      if (samples < 2 || samples > MAX_SAMPLES) {
         throw new IllegalArgumentException(String.format("The number of samples should be >= %s and <= %s, got %s.", 2, MAX_SAMPLES, samples));
      }
      if ((samples & (samples - 1)) != 0) {
         throw new IllegalArgumentException("The number of samples must be a power of two.");
      }
      this.samples = samples;
      this.setClearColor(1.0F, 1.0F, 1.0F, 0.0F);
   }

   @Override
   public void bindWrite(boolean setViewport) {
      super.bindWrite(setViewport);
      if (!this.active) {
         ACTIVE_FRAMEBUFFERS.add(this);
         this.active = true;
      }
   }

   @Override
   public void resize(int width, int height) {
      if (this.width != width || this.height != height) {
         super.resize(width, height);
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

      if (this.colorRenderbuffer > -1) {
         org.lwjgl.opengl.GL30C.glDeleteRenderbuffers(this.colorRenderbuffer);
         this.colorRenderbuffer = -1;
      }

      if (this.depthRenderbuffer > -1) {
         org.lwjgl.opengl.GL30C.glDeleteRenderbuffers(this.depthRenderbuffer);
         this.depthRenderbuffer = -1;
      }

      this.colorTextureId = -1;
      this.depthBufferId = -1;
      this.width = -1;
      this.height = -1;
   }

   public static MultisampleFramebuffer getOrCreate(int samples) {
      return FRAMEBUFFERS.computeIfAbsent(samples, MultisampleFramebuffer::new);
   }

   public static void renderWithMsaa(int samples, RenderTarget target, Runnable drawAction) {
      try (var scope = new DrawScope()) {
         scope.bind(target, getOrCreate(samples));
         drawAction.run();
         scope.resolve();
      }
   }

   private void copyFrom(RenderTarget target) {
      RenderSystem.assertOnRenderThread();
      var colorOverride = RenderSystem.outputColorTextureOverride;
      boolean overridden = target == Minecraft.getInstance().getMainRenderTarget() && colorOverride != null;
      int width = overridden ? colorOverride.texture().getWidth(0) : target.width;
      int height = overridden ? colorOverride.texture().getHeight(0) : target.height;
      int sourceFramebuffer = OpenGlTargets.framebuffer(target);
      resize(width, height);
      sourceFramebufferId = sourceFramebuffer;
      blitColor(sourceFramebuffer, frameBufferId);
      bindWrite(true);
   }

   private void copyToSource() {
      blitColor(frameBufferId, sourceFramebufferId);
   }

   private void blitColor(int read, int draw) {
      GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, read);
      GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, draw);
      GlStateManager._glBlitFrameBuffer(0, 0, width, height, 0, 0, width, height, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST);
   }
}
