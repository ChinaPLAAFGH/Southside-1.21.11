package cc.polyfrost.oneconfig.platform.impl;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.MultiBufferSource.BufferSource;
import org.joml.Matrix4f;

public class ImmediateVertexBuffer {
   public final BufferSource vertexConsumers;
   public Matrix4f matrix = new Matrix4f().identity();

   public Matrix4f getMatrix() {
      return this.matrix;
   }

   public ImmediateVertexBuffer withMatrix(PoseStack matrices) {
      return this.withMatrix(matrices.last().pose());
   }

   public ImmediateVertexBuffer withMatrix(Matrix4f matrix) {
      this.matrix = matrix;
      return this;
   }

   public ImmediateVertexBuffer(int capacity) {
      ByteBufferBuilder allocator = new ByteBufferBuilder(capacity);
      this.vertexConsumers = MultiBufferSource.immediate(allocator);
   }

   public BufferSource getVertexConsumers() {
      return this.vertexConsumers;
   }
}
