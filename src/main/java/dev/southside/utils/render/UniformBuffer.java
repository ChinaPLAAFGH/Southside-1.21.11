package dev.southside.utils.render;

import org.lwjgl.opengl.GL45C;

public class UniformBuffer implements AutoCloseable {
   public int bufferId;

   public final int getId() {
      if (this.bufferId == 0) {
         this.bufferId = GL45C.glGenBuffers();
      }

      return this.bufferId;
   }

   public void allocateStorage(long size) {
      GL45C.glBindBuffer(GL45C.GL_UNIFORM_BUFFER, this.getId());
      GL45C.nglBufferData(GL45C.GL_UNIFORM_BUFFER, size, 0L, GL45C.GL_DYNAMIC_DRAW);
   }

   public void uploadSubData(long offset, long size, long dataAddress) {
      GL45C.glBindBuffer(GL45C.GL_UNIFORM_BUFFER, this.getId());
      GL45C.nglBufferSubData(GL45C.GL_UNIFORM_BUFFER, offset, size, dataAddress);
   }

   public void bindBase() {
      GL45C.glBindBufferBase(GL45C.GL_UNIFORM_BUFFER, 0, this.getId());
   }

   public void bindRange(int bindingIndex, long offset, long size) {
      GL45C.glBindBufferRange(GL45C.GL_UNIFORM_BUFFER, bindingIndex, this.getId(), offset, size);
   }

   @Override
   public void close() {
      if (this.bufferId != 0) {
         GL45C.glDeleteBuffers(this.bufferId);
      }

      this.bufferId = 0;
   }
}
