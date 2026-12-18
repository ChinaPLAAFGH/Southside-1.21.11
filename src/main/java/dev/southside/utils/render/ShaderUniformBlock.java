package dev.southside.utils.render;

import dev.southside.render.GlProgram;
import org.lwjgl.opengl.GL45C;

public class ShaderUniformBlock {
   public final GlProgram program;
   public final int blockIndex;

   public ShaderUniformBlock(GlProgram program, String name) {
      this.program = program;
      this.blockIndex = GL45C.glGetUniformBlockIndex(program.getProgramId(), name);
   }

   public GlProgram getProgram() {
      return this.program;
   }

   public int getBlockIndex() {
      return this.blockIndex;
   }

   public void bind() {
      GL45C.glUniformBlockBinding(this.program.getProgramId(), this.blockIndex, 0);
   }
}
