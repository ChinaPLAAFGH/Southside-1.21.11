package dev.southside.render;

import dev.southside.utils.render.ShaderStorageBlock;
import dev.southside.utils.render.ShaderUniform;
import dev.southside.utils.render.ShaderUniformBlock;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import java.util.Map;
import org.lwjgl.opengl.GL45C;

public class GlProgram {
   public static int currentProgramId;
   public int previousProgramId;
   public int programId;
   public final Map<Integer, ShaderStorageBlock> shaderStorageBlocks = new Object2ObjectOpenHashMap<>();
   public final Map<String, ShaderUniformBlock> uniformBlocks = new Object2ObjectOpenHashMap<>();
   public final Map<String, ShaderUniform> uniforms = new Object2ObjectOpenHashMap<>();

   public GlProgram(int programId) {
      this.programId = programId;
      GL45C.glBindFragDataLocation(programId, 0, "fragColor");
   }

   public int getProgramId() {
      return this.programId;
   }

   public void bind() {
      currentProgramId = GL45C.glGetInteger(GL45C.GL_CURRENT_PROGRAM);
      if (currentProgramId != this.programId) {
         // Uniform uploads bind the same program repeatedly; retain the outer caller's program.
         this.previousProgramId = currentProgramId;
         GL45C.glUseProgram(this.programId);
         currentProgramId = this.programId;
      }
   }

   public void restorePreviousProgram() {
      GL45C.glUseProgram(this.previousProgramId);
      currentProgramId = this.previousProgramId;
   }

   public ShaderUniform getUniform(String name) {
      return this.uniforms.computeIfAbsent(name, uniformName -> new ShaderUniform(this, uniformName));
   }

   public void bindUniformBlock(String name) {
      ShaderUniformBlock block = this.uniformBlocks.computeIfAbsent(name, blockName -> new ShaderUniformBlock(this, blockName));
      block.bind();
   }

   public void bindStorageBlock(int blockIndex, int bindingIndex) {
      ShaderStorageBlock block = this.shaderStorageBlocks.computeIfAbsent(blockIndex, index -> new ShaderStorageBlock(this, index));
      block.bindTo(bindingIndex);
   }

   public void flushUniforms() {
      for (ShaderUniform uniform : this.uniforms.values()) {
         uniform.flushPending();
      }
   }

   public boolean hasUniformBlocks() {
      return !this.uniformBlocks.isEmpty();
   }

   public void delete() {
      GL45C.glDeleteProgram(this.programId);
      this.programId = 0;
   }
}
