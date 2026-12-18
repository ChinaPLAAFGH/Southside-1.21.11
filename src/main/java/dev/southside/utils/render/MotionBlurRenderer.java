package dev.southside.utils.render;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.opengl.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat.Mode;
import java.nio.FloatBuffer;
import net.minecraft.client.CameraType;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import org.lwjgl.opengl.EXTBlendColor;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL14C;
import org.lwjgl.opengl.GL20C;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.system.MemoryStack;

public final class MotionBlurRenderer {
   private RenderTarget history;
   private ClientLevel world;
   private Entity camera;
   private CameraType perspective;
   private long lastFrame;

   public void render(RenderTarget target, ClientLevel world, Entity camera, CameraType perspective, double halfLife) {
      int width = target.width;
      int height = target.height;
      if (width <= 0 || height <= 0) {
         invalidate();
         return;
      }

      long now = System.nanoTime();
      long elapsed = now - lastFrame;
      boolean sameSize = history != null && history.width == width && history.height == height;
      boolean continuous = sameSize && lastFrame != 0 && elapsed > 0 && elapsed <= 250_000_000L
         && this.world == world && this.camera == camera && this.perspective == perspective;

      GlStateManagerUtil.pushState();
      try (MemoryStack stack = MemoryStack.stackPush()) {
         try {
            GlStateManager._disableScissorTest();
            if (!sameSize) {
               if (history == null) {
                  history = new TextureTarget("Southside motion history", width, height, false);
               } else {
                  history.resize(width, height);
               }
            }
            if (continuous) {
               dev.southside.utils.render.OpenGlTargets.bind(target, true);
               drawHistory(target, (float)Math.exp(-Math.log(2.0) * elapsed / (halfLife * 1_000_000.0)), stack);
            }

            // Accumulate the composited result. The sampled image is never attached to the draw target.
            GlStateManager._glBindFramebuffer(GL30C.GL_READ_FRAMEBUFFER, dev.southside.utils.render.OpenGlTargets.framebuffer(target));
            GlStateManager._glBindFramebuffer(GL30C.GL_DRAW_FRAMEBUFFER, dev.southside.utils.render.OpenGlTargets.framebuffer(history));
            GlStateManager._glBlitFrameBuffer(0, 0, width, height, 0, 0, width, height,
               GL11C.GL_COLOR_BUFFER_BIT, GL11C.GL_NEAREST);
            this.world = world;
            this.camera = camera;
            this.perspective = perspective;
            lastFrame = now;
         } finally {
            dev.southside.utils.render.OpenGlTargets.bind(target, true);
         }
      } finally {
         GlStateManagerUtil.popState();
      }
   }

   private static final com.mojang.blaze3d.pipeline.RenderPipeline HISTORY_PIPELINE =
      com.mojang.blaze3d.pipeline.RenderPipeline.builder()
         .withLocation(net.minecraft.resources.Identifier.fromNamespaceAndPath("southside", "pipeline/motion_history"))
         .withVertexShader("core/screenquad").withFragmentShader("core/blit_screen")
         .withSampler("InSampler")
         .withBlend(new com.mojang.blaze3d.pipeline.BlendFunction(
            com.mojang.blaze3d.platform.SourceFactor.CONSTANT_ALPHA,
            com.mojang.blaze3d.platform.DestFactor.ONE_MINUS_CONSTANT_ALPHA,
            com.mojang.blaze3d.platform.SourceFactor.ZERO,
            com.mojang.blaze3d.platform.DestFactor.ONE))
         .withDepthWrite(false).withCull(false)
         .withDepthTestFunction(com.mojang.blaze3d.platform.DepthTestFunction.NO_DEPTH_TEST)
         .withVertexFormat(DefaultVertexFormat.EMPTY, Mode.TRIANGLES).build();

   private void drawHistory(RenderTarget target, float weight, MemoryStack stack) {
      FloatBuffer blendColor = stack.mallocFloat(4);
      GL11C.glGetFloatv(EXTBlendColor.GL_BLEND_COLOR_EXT, blendColor);
      int blendEquation = GL11C.glGetInteger(GL20C.GL_BLEND_EQUATION_RGB);
      int alphaEquation = GL11C.glGetInteger(GL20C.GL_BLEND_EQUATION_ALPHA);
      try {
         GL20C.glBlendEquationSeparate(GL14C.GL_FUNC_ADD, GL14C.GL_FUNC_ADD);
         GL14C.glBlendColor(0, 0, 0, weight);
         var output = RenderSystem.outputColorTextureOverride != null
            ? RenderSystem.outputColorTextureOverride : target.getColorTextureView();
         try (var pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
               () -> "Southside motion history", output, java.util.OptionalInt.empty())) {
            pass.setPipeline(HISTORY_PIPELINE);
            pass.bindTexture("InSampler", history.getColorTextureView(),
               RenderSystem.getSamplerCache().getClampToEdge(com.mojang.blaze3d.textures.FilterMode.NEAREST));
            pass.draw(0, 3);
         }
      } finally {
         GL20C.glBlendEquationSeparate(blendEquation, alphaEquation);
         GL14C.glBlendColor(blendColor.get(0), blendColor.get(1), blendColor.get(2), blendColor.get(3));
      }
   }

   public void invalidate() {
      world = null;
      camera = null;
      lastFrame = 0;
   }

   public boolean close() {
      invalidate();
      if (history == null) {
         return false;
      }
      history.destroyBuffers();
      history = null;
      return true;
   }
}
