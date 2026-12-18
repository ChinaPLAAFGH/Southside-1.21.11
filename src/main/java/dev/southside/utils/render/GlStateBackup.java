package dev.southside.utils.render;

import org.lwjgl.opengl.GL;
import com.mojang.blaze3d.opengl.GlStateManager;
import org.lwjgl.opengl.GL45;

final class GlStateBackup {
   private final int glVersion;
   private final int[] activeTexture = new int[1];
   private final int[] currentProgram = new int[1];
   private final int[] textureBinding = new int[1];
   private final int[] samplerBinding = new int[1];
   private final int[] arrayBufferBinding = new int[1];
   private final int[] vertexArrayBinding = new int[1];
   private final int[] polygonMode = new int[2];
   private final int[] viewport = new int[4];
   private final int[] scissorBox = new int[4];
   private final int[] blendSrcRgb = new int[1];
   private final int[] blendDstRgb = new int[1];
   private final int[] blendSrcAlpha = new int[1];
   private final int[] blendDstAlpha = new int[1];
   private final int[] blendEquationRgb = new int[1];
   private final int[] blendEquationAlpha = new int[1];
   private boolean blendEnabled;
   private boolean cullFaceEnabled;
   private boolean depthTestEnabled;
   private boolean stencilTestEnabled;
   private boolean scissorTestEnabled;
   private boolean primitiveRestartEnabled;
   private boolean depthWriteEnabled;
   private int depthFunction;
   private int drawFramebuffer;
   private int readFramebuffer;
   private int clearStencil;
   private final float[] clearColor = new float[4];
   private final boolean[] colorMask = new boolean[4];
   private final int[] stencilFront = new int[7];
   private final int[] stencilBack = new int[7];

   GlStateBackup(int glVersion) {
      this.glVersion = glVersion;
   }

   void capture() {
      GL45.glGetIntegerv(GL45.GL_ACTIVE_TEXTURE, this.activeTexture);
      // Capture on unit zero through both APIs: managed draws may run inside this scope.
      // Raw glActiveTexture alone leaves Minecraft thinking the previous lightmap unit is active.
      GL45.glActiveTexture(GL45.GL_TEXTURE0);
      GlStateManager._activeTexture(GL45.GL_TEXTURE0);
      GL45.glGetIntegerv(GL45.GL_CURRENT_PROGRAM, this.currentProgram);
      GL45.glGetIntegerv(GL45.GL_TEXTURE_BINDING_2D, this.textureBinding);
      if (glVersion >= 330 || GL.getCapabilities().GL_ARB_sampler_objects) {
         GL45.glGetIntegerv(GL45.GL_SAMPLER_BINDING, this.samplerBinding);
      }

      GL45.glGetIntegerv(GL45.GL_ARRAY_BUFFER_BINDING, this.arrayBufferBinding);
      GL45.glGetIntegerv(GL45.GL_VERTEX_ARRAY_BINDING, this.vertexArrayBinding);
      if (glVersion >= 200) {
         GL45.glGetIntegerv(GL45.GL_POLYGON_MODE, this.polygonMode);
      }

      GL45.glGetIntegerv(GL45.GL_VIEWPORT, this.viewport);
      GL45.glGetIntegerv(GL45.GL_SCISSOR_BOX, this.scissorBox);
      GL45.glGetIntegerv(GL45.GL_BLEND_SRC_RGB, this.blendSrcRgb);
      GL45.glGetIntegerv(GL45.GL_BLEND_DST_RGB, this.blendDstRgb);
      GL45.glGetIntegerv(GL45.GL_BLEND_SRC_ALPHA, this.blendSrcAlpha);
      GL45.glGetIntegerv(GL45.GL_BLEND_DST_ALPHA, this.blendDstAlpha);
      GL45.glGetIntegerv(GL45.GL_BLEND_EQUATION_RGB, this.blendEquationRgb);
      GL45.glGetIntegerv(GL45.GL_BLEND_EQUATION_ALPHA, this.blendEquationAlpha);
      this.blendEnabled = GL45.glIsEnabled(GL45.GL_BLEND);
      this.cullFaceEnabled = GL45.glIsEnabled(GL45.GL_CULL_FACE);
      this.depthTestEnabled = GL45.glIsEnabled(GL45.GL_DEPTH_TEST);
      this.stencilTestEnabled = GL45.glIsEnabled(GL45.GL_STENCIL_TEST);
      this.scissorTestEnabled = GL45.glIsEnabled(GL45.GL_SCISSOR_TEST);
      this.primitiveRestartEnabled = glVersion >= 310 && GL45.glIsEnabled(GL45.GL_PRIMITIVE_RESTART);
      this.depthWriteEnabled = GL45.glGetBoolean(GL45.GL_DEPTH_WRITEMASK);
      this.depthFunction = GL45.glGetInteger(GL45.GL_DEPTH_FUNC);
      this.drawFramebuffer = GL45.glGetInteger(GL45.GL_DRAW_FRAMEBUFFER_BINDING);
      this.readFramebuffer = GL45.glGetInteger(GL45.GL_READ_FRAMEBUFFER_BINDING);
      this.clearStencil = GL45.glGetInteger(GL45.GL_STENCIL_CLEAR_VALUE);
      GL45.glGetFloatv(GL45.GL_COLOR_CLEAR_VALUE, this.clearColor);
      try (var memory = org.lwjgl.system.MemoryStack.stackPush()) {
         var mask = memory.malloc(4);
         GL45.glGetBooleanv(GL45.GL_COLOR_WRITEMASK, mask);
         for (int i = 0; i < 4; i++) this.colorMask[i] = mask.get(i) != 0;
      }
      captureStencil(this.stencilFront, false);
      captureStencil(this.stencilBack, true);
   }

   void restore() {
      GlStateManager._glUseProgram(this.currentProgram[0]);
      // Restore both the driver state and Minecraft's cached state after mixed raw/managed drawing.
      GL45.glActiveTexture(GL45.GL_TEXTURE0);
      GlStateManager._activeTexture(GL45.GL_TEXTURE0);
      GL45.glBindTexture(GL45.GL_TEXTURE_2D, this.textureBinding[0]);
      GlStateManager._bindTexture(this.textureBinding[0]);
      if (this.glVersion >= 330 || GL.getCapabilities().GL_ARB_sampler_objects) {
         GL45.glBindSampler(0, this.samplerBinding[0]);
      }

      GL45.glActiveTexture(this.activeTexture[0]);
      GlStateManager._activeTexture(this.activeTexture[0]);
      GL45.glBindVertexArray(this.vertexArrayBinding[0]);
      GL45.glBindBuffer(GL45.GL_ARRAY_BUFFER, this.arrayBufferBinding[0]);
      GL45.glBlendEquationSeparate(this.blendEquationRgb[0], this.blendEquationAlpha[0]);
      GL45.glBlendFuncSeparate(this.blendSrcRgb[0], this.blendDstRgb[0], this.blendSrcAlpha[0], this.blendDstAlpha[0]);
      GlStateManager._blendFuncSeparate(this.blendSrcRgb[0], this.blendDstRgb[0], this.blendSrcAlpha[0], this.blendDstAlpha[0]);
      setEnabled(GL45.GL_BLEND, this.blendEnabled);
      setEnabled(GL45.GL_CULL_FACE, this.cullFaceEnabled);
      setEnabled(GL45.GL_DEPTH_TEST, this.depthTestEnabled);
      setEnabled(GL45.GL_STENCIL_TEST, this.stencilTestEnabled);
      setEnabled(GL45.GL_SCISSOR_TEST, this.scissorTestEnabled);
      if (this.glVersion >= 310) {
         setEnabled(GL45.GL_PRIMITIVE_RESTART, this.primitiveRestartEnabled);
      }
      if (this.glVersion >= 200) {
         GL45.glPolygonMode(GL45.GL_FRONT_AND_BACK, this.polygonMode[0]);
      }

      // Restore the driver and the managed viewport together. Sodium/Iris cache _viewport;
      // restoring only raw GL leaves that cache pointing at the offscreen layer's size.
      GL45.glViewport(this.viewport[0], this.viewport[1], this.viewport[2], this.viewport[3]);
      GlStateManager._viewport(this.viewport[0], this.viewport[1], this.viewport[2], this.viewport[3]);
      GL45.glScissor(this.scissorBox[0], this.scissorBox[1], this.scissorBox[2], this.scissorBox[3]);
      GL45.glDepthFunc(this.depthFunction);
      GlStateManager._depthFunc(this.depthFunction);
      GL45.glDepthMask(this.depthWriteEnabled);
      GlStateManager._depthMask(this.depthWriteEnabled);
      GL45.glClearColor(this.clearColor[0], this.clearColor[1], this.clearColor[2], this.clearColor[3]);
      GL45.glClearStencil(this.clearStencil);
      GL45.glColorMask(this.colorMask[0], this.colorMask[1], this.colorMask[2], this.colorMask[3]);
      GlStateManager._colorMask(this.colorMask[0], this.colorMask[1], this.colorMask[2], this.colorMask[3]);
      restoreStencil(GL45.GL_FRONT, this.stencilFront);
      restoreStencil(GL45.GL_BACK, this.stencilBack);
      GlStateManager._glBindFramebuffer(GL45.GL_DRAW_FRAMEBUFFER, this.drawFramebuffer);
      GlStateManager._glBindFramebuffer(GL45.GL_READ_FRAMEBUFFER, this.readFramebuffer);
   }

   private static void captureStencil(int[] state, boolean back) {
      state[0] = GL45.glGetInteger(back ? GL45.GL_STENCIL_BACK_FUNC : GL45.GL_STENCIL_FUNC);
      state[1] = GL45.glGetInteger(back ? GL45.GL_STENCIL_BACK_REF : GL45.GL_STENCIL_REF);
      state[2] = GL45.glGetInteger(back ? GL45.GL_STENCIL_BACK_VALUE_MASK : GL45.GL_STENCIL_VALUE_MASK);
      state[3] = GL45.glGetInteger(back ? GL45.GL_STENCIL_BACK_WRITEMASK : GL45.GL_STENCIL_WRITEMASK);
      state[4] = GL45.glGetInteger(back ? GL45.GL_STENCIL_BACK_FAIL : GL45.GL_STENCIL_FAIL);
      state[5] = GL45.glGetInteger(back ? GL45.GL_STENCIL_BACK_PASS_DEPTH_FAIL : GL45.GL_STENCIL_PASS_DEPTH_FAIL);
      state[6] = GL45.glGetInteger(back ? GL45.GL_STENCIL_BACK_PASS_DEPTH_PASS : GL45.GL_STENCIL_PASS_DEPTH_PASS);
   }

   private static void restoreStencil(int face, int[] state) {
      GL45.glStencilFuncSeparate(face, state[0], state[1], state[2]);
      GL45.glStencilMaskSeparate(face, state[3]);
      GL45.glStencilOpSeparate(face, state[4], state[5], state[6]);
   }

   private static void setEnabled(int capability, boolean enabled) {
      if (enabled) {
         GL45.glEnable(capability);
      } else {
         GL45.glDisable(capability);
      }
      switch (capability) {
         case GL45.GL_BLEND -> { if (enabled) GlStateManager._enableBlend(); else GlStateManager._disableBlend(); }
         case GL45.GL_CULL_FACE -> { if (enabled) GlStateManager._enableCull(); else GlStateManager._disableCull(); }
         case GL45.GL_DEPTH_TEST -> { if (enabled) GlStateManager._enableDepthTest(); else GlStateManager._disableDepthTest(); }
         case GL45.GL_SCISSOR_TEST -> { if (enabled) GlStateManager._enableScissorTest(); else GlStateManager._disableScissorTest(); }
      }
   }
}
