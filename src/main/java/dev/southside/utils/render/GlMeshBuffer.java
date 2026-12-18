package dev.southside.utils.render;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.opengl.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.opengl.GlConst;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat.Mode;
import dev.southside.render.GlProgram;
import dev.southside.render.ShaderRegistry;
import dev.southside.utils.MinecraftInstance;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import net.minecraft.client.Camera;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.lwjgl.opengl.GL45C;
import org.lwjgl.system.MemoryUtil;

public class GlMeshBuffer {
   public final int vertexBufferId;
   public final int indexBufferId;
   public final int vaoId;
   public ByteBuffer vertexData;
   public ByteBuffer indexData;
   public final VertexFormat vertexFormat;
   public final Mode drawMode;
   public GlProgram shader;
   public Matrix4f modelViewMatrix;
   public RenderTarget framebuffer;
   public Matrix4f projectionMatrix;
   public boolean skipUniformSetup;
   public FloatBuffer modelViewBuffer;
   public static FloatBuffer matrixUniformBuffer;
   public static FloatBuffer screenSizeBuffer;
   public static long screenSizeAddress;

   public GlMeshBuffer(VertexFormat vertexFormat, Mode drawMode) {
      this.vertexFormat = vertexFormat;
      this.drawMode = drawMode;
      this.vertexBufferId = GlStateManager._glGenBuffers();
      this.indexBufferId = GlStateManager._glGenBuffers();
      this.vaoId = GlStateManager._glGenVertexArrays();
      int previousIndexBufferId = GL45C.glGetInteger(GL45C.GL_ELEMENT_ARRAY_BUFFER_BINDING);
      GlStateManager._glBindVertexArray(this.vaoId);
      GlStateManager._glBindBuffer(GL45C.GL_ARRAY_BUFFER, this.vertexBufferId);
      GlStateManager._glBindBuffer(GL45C.GL_ELEMENT_ARRAY_BUFFER, this.indexBufferId);
      OpenGlVertexFormat.setup(vertexFormat);
      GlStateManager._glBindBuffer(GL45C.GL_ARRAY_BUFFER, 0);
      GlStateManager._glBindBuffer(GL45C.GL_ELEMENT_ARRAY_BUFFER, previousIndexBufferId);
      GlStateManager._glBindVertexArray(0);
   }

   public void setShader(GlProgram shader) {
      this.shader = shader;
   }

   public GlProgram getShader() {
      return this.shader;
   }

   public void setProjectionMatrix(Matrix4f projectionMatrix) {
      this.projectionMatrix = projectionMatrix;
   }

   public void setModelViewMatrix(Matrix4f modelViewMatrix) {
      this.modelViewMatrix = modelViewMatrix;
   }

   public void setFramebuffer(RenderTarget framebuffer) {
      this.framebuffer = framebuffer;
   }

   public int getFramebufferId(RenderTarget framebuffer) {
      return dev.southside.utils.render.OpenGlTargets.framebuffer(framebuffer);
   }

   public void disableUniformSetup() {
      this.skipUniformSetup = true;
   }

   public void setVertexData(ByteBuffer vertexData) {
      this.vertexData = vertexData;
   }

   public void setIndexData(ByteBuffer indexData) {
      this.indexData = indexData;
   }

   public void draw(int indexCount) {
      if (this.shader != null) {
         int previousArrayBufferId = GL45C.glGetInteger(GL45C.GL_ARRAY_BUFFER_BINDING);
         int previousVaoId = GL45C.glGetInteger(GL45C.GL_VERTEX_ARRAY_BINDING);
         int previousIndexBufferId = GL45C.glGetInteger(GL45C.GL_ELEMENT_ARRAY_BUFFER_BINDING);
         this.uploadVertexBuffer(this.vertexData);
         this.uploadIndexBuffer(this.indexData, previousIndexBufferId);
         this.shader.bind();
         if (!this.skipUniformSetup) {
            if (!this.shader.hasUniformBlocks()) {
               ShaderUniform projectionUniform = this.shader.getUniform("ProjMat");
               Matrix4f activeProjectionMatrix = this.projectionMatrix != null ? this.projectionMatrix : WorldToScreen.positionMatrix;
               projectionUniform.setMatrix4Buffer(activeProjectionMatrix);
               Camera camera = MinecraftInstance.client.gameRenderer.getMainCamera();
               Matrix4f modelViewMatrix = new Matrix4f().rotation(camera.rotation().conjugate(new Quaternionf()));
               modelViewMatrix.mul(RenderSystem.getModelViewStack());
               this.shader.getUniform("ModelMat").setMatrix4Buffer(modelViewMatrix);
               this.shader
                  .getUniform("ScreenSize")
                  .queueFloat2((float)MinecraftInstance.client.getMainRenderTarget().width, (float)MinecraftInstance.client.getMainRenderTarget().height);
            } else {
               UniformBuffer matrixUniformBlock = ShaderRegistry.getOrCreateUniformBlock("matrix");
               matrixUniformBlock.bindBase();
               if (this.modelViewBuffer == null) {
                  this.modelViewBuffer = MemoryUtil.memAllocFloat(64);
               }

               Camera blockCamera = MinecraftInstance.client.gameRenderer.getMainCamera();
               Matrix4f blockModelViewMatrix = new Matrix4f().rotation(blockCamera.rotation().conjugate(new Quaternionf()));
               blockModelViewMatrix.mul(RenderSystem.getModelViewStack());
               blockModelViewMatrix.get(this.modelViewBuffer);
               matrixUniformBlock.uploadSubData(64L, 64L, MemoryUtil.memAddress0(this.modelViewBuffer));
            }
         }

         this.shader.flushUniforms();
         GlStateManager._glBindVertexArray(this.vaoId);
         GlStateManager._glBindBuffer(GL45C.GL_ARRAY_BUFFER, this.vertexBufferId);
         GlStateManager._glBindBuffer(GL45C.GL_ELEMENT_ARRAY_BUFFER, this.indexBufferId);
         // A managed effect can close a render pass between world-batch flushes.
         // Rebind on every draw, including the active MSAA target and output overrides.
         RenderTarget target = this.framebuffer != null ? this.framebuffer : MinecraftInstance.client.getMainRenderTarget();
         OpenGlTargets.bind(target, true);
         GlStateManager._glBindFramebuffer(GL45C.GL_DRAW_FRAMEBUFFER,
            MultisampleFramebuffer.redirectFramebuffer(this.getFramebufferId(target)));
         GlStateManager._drawElements(GlConst.toGl(this.drawMode), indexCount, GL45C.GL_UNSIGNED_INT, 0L);
         GlStateManager._glBindVertexArray(previousVaoId);
         GlStateManager._glBindBuffer(GL45C.GL_ELEMENT_ARRAY_BUFFER, previousIndexBufferId);
         GlStateManager._glBindBuffer(GL45C.GL_ARRAY_BUFFER, previousArrayBufferId);
         this.shader.restorePreviousProgram();
      }
   }

   public void uploadVertexBuffer(ByteBuffer vertexData) {
      GlStateManager._glBindBuffer(GL45C.GL_ARRAY_BUFFER, this.vertexBufferId);
      GlStateManager._glBufferData(GL45C.GL_ARRAY_BUFFER, vertexData, GL45C.GL_DYNAMIC_DRAW);
      GlStateManager._glBindBuffer(GL45C.GL_ARRAY_BUFFER, 0);
   }

   public void uploadIndexBuffer(ByteBuffer indexData, int previousIndexBufferId) {
      GlStateManager._glBindBuffer(GL45C.GL_ELEMENT_ARRAY_BUFFER, this.indexBufferId);
      GlStateManager._glBufferData(GL45C.GL_ELEMENT_ARRAY_BUFFER, indexData, GL45C.GL_DYNAMIC_DRAW);
      GlStateManager._glBindBuffer(GL45C.GL_ELEMENT_ARRAY_BUFFER, previousIndexBufferId);
   }

   public static void uploadMatrixUniforms(Matrix4f matrix) {
      UniformBuffer matrixUniformBlock = ShaderRegistry.getOrCreateUniformBlock("matrix");
      if (matrixUniformBuffer == null) {
         matrixUniformBuffer = MemoryUtil.memAllocFloat(64);
      }

      if (screenSizeBuffer == null) {
         screenSizeBuffer = MemoryUtil.memAllocFloat(8);
         screenSizeAddress = MemoryUtil.memAddress0(screenSizeBuffer);
      }

      matrix.get(matrixUniformBuffer);
      MemoryUtil.memPutFloat(screenSizeAddress, (float)MinecraftInstance.client.getMainRenderTarget().width);
      MemoryUtil.memPutFloat(screenSizeAddress + 4L, (float)MinecraftInstance.client.getMainRenderTarget().height);
      matrixUniformBlock.uploadSubData(0L, 64L, MemoryUtil.memAddress0(matrixUniformBuffer));
      matrixUniformBlock.uploadSubData(128L, 8L, screenSizeAddress);
   }
}
