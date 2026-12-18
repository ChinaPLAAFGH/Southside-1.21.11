package dev.southside.utils.render;

import dev.southside.render.GlProgram;
import org.lwjgl.opengl.GL45C;

public class ShaderStorageBlock {
   public final GlProgram program;
   public final int blockIndex;

   public ShaderStorageBlock(GlProgram program, int blockIndex) {
      this.program = program;
      this.blockIndex = blockIndex;
   }

   public GlProgram getProgram() {
      return this.program;
   }

   public int getBlockIndex() {
      return this.blockIndex;
   }

   public void bindTo(int bindingIndex) {
      GL45C.glShaderStorageBlockBinding(this.program.getProgramId(), this.blockIndex, bindingIndex);
   }
}
