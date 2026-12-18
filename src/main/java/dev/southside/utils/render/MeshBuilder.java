package dev.southside.utils.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat.Mode;
import dev.southside.render.GlProgram;
import dev.southside.utils.MinecraftInstance;
import java.awt.Color;
import java.nio.ByteBuffer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4fStack;
import org.lwjgl.system.MemoryUtil;

public class MeshBuilder {
   public final GlMeshBuffer renderer;
   public PoseStack matrixStack;
   public final VertexFormat vertexFormat;
   public final Mode drawMode;
   public final int vertexStride;
   public final int firstVertexCount;
   public ByteBuffer vertexData;
   public long vertexDataAddress;
   public long vertexWritePointer;
   public ByteBuffer indexData;
   public long indexDataAddress;
   public int vertexCount;
   public int indexCount;
   public boolean building;
   public boolean worldSpace;

   public MeshBuilder(GlProgram shader, VertexFormat vertexFormat, Mode drawMode) {
      this.renderer = new GlMeshBuffer(vertexFormat, drawMode);
      this.renderer.setShader(shader);
      this.vertexFormat = vertexFormat;
      this.drawMode = drawMode;
      this.indexData = MemoryUtil.memAlloc(2048);
      this.indexDataAddress = MemoryUtil.memAddress0(this.indexData);
      this.vertexData = MemoryUtil.memAlloc(1024);
      this.vertexWritePointer = this.vertexDataAddress = MemoryUtil.memAddress0(this.vertexData);
      this.vertexStride = vertexFormat.getVertexSize();
      this.firstVertexCount = drawMode.primitiveLength;
   }

   public MeshBuilder(GlMeshBuffer renderer) {
      this.renderer = renderer;
      this.vertexFormat = renderer.vertexFormat;
      this.drawMode = renderer.drawMode;
      this.indexData = MemoryUtil.memAlloc(2048);
      this.indexDataAddress = MemoryUtil.memAddress0(this.indexData);
      this.vertexData = MemoryUtil.memAlloc(1024);
      this.vertexWritePointer = this.vertexDataAddress = MemoryUtil.memAddress0(this.vertexData);
      this.vertexStride = this.vertexFormat.getVertexSize();
      this.firstVertexCount = this.drawMode.primitiveLength;
   }

   public void enableWorldSpace() {
      this.worldSpace = true;
   }

   public void disableWorldSpace() {
      this.worldSpace = false;
   }

   public MeshBuilder setMatrixStack(PoseStack matrices) {
      this.matrixStack = matrices;
      return this;
   }

   public GlProgram getShader() {
      return this.renderer.getShader();
   }

   public void begin() {
      if (this.building) {
         throw new IllegalStateException("Mesh.begin() called while already building.");
      } else {
         this.building = true;
         this.vertexWritePointer = this.vertexDataAddress;
         this.vertexCount = 0;
         this.indexCount = 0;
      }
   }

   public MeshBuilder addVertex(float x, float y, float z) {
      long writeAddress = this.vertexWritePointer;
      if (this.worldSpace) {
         float cameraRelativeX = (float)((double)x - MinecraftInstance.client.getEntityRenderDispatcher().camera.position().x());
         float cameraRelativeZ = (float)((double)z - MinecraftInstance.client.getEntityRenderDispatcher().camera.position().z());
         MemoryUtil.memPutFloat(writeAddress, cameraRelativeX);
         MemoryUtil.memPutFloat(writeAddress + 4L, y);
         MemoryUtil.memPutFloat(writeAddress + 8L, cameraRelativeZ);
      } else {
         MemoryUtil.memPutFloat(writeAddress, x);
         MemoryUtil.memPutFloat(writeAddress + 4L, y);
         MemoryUtil.memPutFloat(writeAddress + 8L, z);
      }

      this.vertexWritePointer += 12L;
      return this;
   }

   public MeshBuilder addVertex(double x, double y, double z) {
      return this.addVertex((float)x, (float)y, (float)z);
   }

   public MeshBuilder addVertex(float x, float y) {
      return this.addVertex(x, y, 0.0F);
   }

   public MeshBuilder addVertex(double x, double y) {
      return this.addVertex(x, y, 0.0);
   }

   public MeshBuilder color(int red, int green, int blue, int alpha) {
      long writeAddress = this.vertexWritePointer;
      MemoryUtil.memPutByte(writeAddress, (byte)red);
      MemoryUtil.memPutByte(writeAddress + 1L, (byte)green);
      MemoryUtil.memPutByte(writeAddress + 2L, (byte)blue);
      MemoryUtil.memPutByte(writeAddress + 3L, (byte)alpha);
      this.vertexWritePointer += 4L;
      return this;
   }

   public MeshBuilder color(float red, float green, float blue, float alpha) {
      return this.color((int)red * 255, (int)green * 255, (int)blue * 255, (int)alpha * 255);
   }

   public MeshBuilder color(Color color) {
      return this.color(color.getRed(), color.getGreen(), color.getBlue(), color.getAlpha());
   }

   public MeshBuilder color(int rgb) {
      return this.color(new Color(rgb));
   }

   public int vertex() {
      this.ensureCapacity(1, 0);
      return this.vertexCount++;
   }

   public void addLine(int vertex1, int vertex2) {
      this.ensureLineCapacity();
      long indexWriteAddress = this.indexDataAddress + (long)this.indexCount * 4L;
      MemoryUtil.memPutInt(indexWriteAddress, vertex1);
      MemoryUtil.memPutInt(indexWriteAddress + 4L, vertex2);
      this.indexCount += 2;
   }

   public void addTriangle(int vertex1, int vertex2, int vertex3) {
      this.ensureTriangleCapacity();
      long indexWriteAddress = this.indexDataAddress + (long)this.indexCount * 4L;
      MemoryUtil.memPutInt(indexWriteAddress, vertex1);
      MemoryUtil.memPutInt(indexWriteAddress + 4L, vertex2);
      MemoryUtil.memPutInt(indexWriteAddress + 8L, vertex3);
      this.indexCount += 3;
   }

   public void addQuad(int vertex1, int vertex2, int vertex3, int vertex4) {
      this.ensureQuadCapacity();
      long indexWriteAddress = this.indexDataAddress + (long)this.indexCount * 4L;
      MemoryUtil.memPutInt(indexWriteAddress, vertex1);
      MemoryUtil.memPutInt(indexWriteAddress + 4L, vertex2);
      MemoryUtil.memPutInt(indexWriteAddress + 8L, vertex3);
      MemoryUtil.memPutInt(indexWriteAddress + 12L, vertex3);
      MemoryUtil.memPutInt(indexWriteAddress + 16L, vertex4);
      MemoryUtil.memPutInt(indexWriteAddress + 20L, vertex1);
      this.indexCount += 6;
   }

   public void addBoxFaces(AABB box, Color color) {
      int bottomNorthWest = this.addVertex(box.minX, box.minY, box.minZ).color(color).vertex();
      int bottomSouthWest = this.addVertex(box.minX, box.minY, box.maxZ).color(color).vertex();
      int bottomNorthEast = this.addVertex(box.maxX, box.minY, box.minZ).color(color).vertex();
      int bottomSouthEast = this.addVertex(box.maxX, box.minY, box.maxZ).color(color).vertex();
      int topNorthWest = this.addVertex(box.minX, box.maxY, box.minZ).color(color).vertex();
      int topSouthWest = this.addVertex(box.minX, box.maxY, box.maxZ).color(color).vertex();
      int topNorthEast = this.addVertex(box.maxX, box.maxY, box.minZ).color(color).vertex();
      int topSouthEast = this.addVertex(box.maxX, box.maxY, box.maxZ).color(color).vertex();
      this.addQuad(bottomNorthWest, bottomSouthWest, topSouthWest, topNorthWest);
      this.addQuad(bottomNorthEast, topNorthEast, topSouthEast, bottomSouthEast);
      this.addQuad(bottomNorthWest, topNorthWest, topNorthEast, bottomNorthEast);
      this.addQuad(bottomSouthWest, bottomSouthEast, topSouthEast, topSouthWest);
      this.addQuad(bottomNorthWest, bottomNorthEast, bottomSouthEast, bottomSouthWest);
      this.addQuad(topNorthWest, topSouthWest, topSouthEast, topNorthEast);
   }

   public void addBoxEdges(AABB box, Color color) {
      int bottomNorthWest = this.addVertex(box.minX, box.minY, box.minZ).color(color).vertex();
      int bottomSouthWest = this.addVertex(box.minX, box.minY, box.maxZ).color(color).vertex();
      int bottomNorthEast = this.addVertex(box.maxX, box.minY, box.minZ).color(color).vertex();
      int bottomSouthEast = this.addVertex(box.maxX, box.minY, box.maxZ).color(color).vertex();
      int topNorthWest = this.addVertex(box.minX, box.maxY, box.minZ).color(color).vertex();
      int topSouthWest = this.addVertex(box.minX, box.maxY, box.maxZ).color(color).vertex();
      int topNorthEast = this.addVertex(box.maxX, box.maxY, box.minZ).color(color).vertex();
      int topSouthEast = this.addVertex(box.maxX, box.maxY, box.maxZ).color(color).vertex();
      this.addLine(bottomNorthWest, topNorthWest);
      this.addLine(bottomSouthWest, topSouthWest);
      this.addLine(bottomNorthEast, topNorthEast);
      this.addLine(bottomSouthEast, topSouthEast);
      this.addLine(bottomNorthWest, bottomSouthWest);
      this.addLine(bottomNorthEast, bottomSouthEast);
      this.addLine(bottomNorthWest, bottomNorthEast);
      this.addLine(bottomSouthWest, bottomSouthEast);
      this.addLine(topNorthWest, topSouthWest);
      this.addLine(topNorthEast, topSouthEast);
      this.addLine(topNorthWest, topNorthEast);
      this.addLine(topSouthWest, topSouthEast);
   }

   public void end() {
      if (!this.building) {
         throw new IllegalStateException("Mesh.end() called while not building.");
      } else {
         this.building = false;
         this.renderer.setIndexData(this.getIndexBuffer());
         this.renderer.setVertexData(this.getVertexBuffer());
      }
   }

   public void flush() {
      Matrix4fStack modelViewStack = RenderSystem.getModelViewStack();
      modelViewStack.pushMatrix();
      try {
         if (this.matrixStack != null) {
            modelViewStack.mul(this.matrixStack.last().pose());
         }

         if (this.worldSpace) {
            Vec3 cameraPosition = MinecraftInstance.client.gameRenderer.getMainCamera().position();
            modelViewStack.translate(0.0F, (float)(-cameraPosition.y), 0.0F);
         }

         this.renderer.draw(this.indexCount);
      } finally {
         modelViewStack.popMatrix();
      }
   }

   public void draw() {
      this.end();
      if (this.indexCount == 0) return;
      GlStateManagerUtil.disableDepth();
      GlStateManagerUtil.enableBlend();
      GlStateManagerUtil.disableCull();
      this.flush();
   }

   public boolean isBuilding() {
      return this.building;
   }

   public int getVertexCount() {
      return this.vertexCount;
   }

   public int getIndexCount() {
      return this.indexCount;
   }

   public int getVertexDataSize() {
      return (int)(this.vertexWritePointer - this.vertexDataAddress);
   }

   public ByteBuffer getVertexBuffer() {
      this.vertexData.limit(this.getVertexDataSize());
      return this.vertexData;
   }

   public ByteBuffer getIndexBuffer() {
      this.indexData.limit(this.indexCount * 4);
      return this.indexData;
   }

   public void ensureCapacity(int additionalVertices, int additionalIndices) {
      if ((this.vertexCount + additionalVertices) * this.vertexStride >= this.vertexData.capacity()) {
         int vertexDataSize = this.getVertexDataSize();
         int newVertexCapacity = this.vertexData.capacity() * 2;
         ByteBuffer newVertexData = MemoryUtil.memAlloc(newVertexCapacity);
         MemoryUtil.memCopy(MemoryUtil.memAddress0(this.vertexData), MemoryUtil.memAddress0(newVertexData), (long)vertexDataSize);
         MemoryUtil.memFree(this.vertexData);
         this.vertexData = newVertexData;
         this.vertexDataAddress = MemoryUtil.memAddress0(this.vertexData);
         this.vertexWritePointer = this.vertexDataAddress + (long)vertexDataSize;
      }

      if ((this.indexCount + additionalIndices) * 4 >= this.indexData.capacity()) {
         int newIndexCapacity = this.indexData.capacity() * 2;
         ByteBuffer newIndexData = MemoryUtil.memAlloc(newIndexCapacity);
         MemoryUtil.memCopy(MemoryUtil.memAddress0(this.indexData), MemoryUtil.memAddress0(newIndexData), (long)this.indexCount * 4L);
         MemoryUtil.memFree(this.indexData);
         this.indexData = newIndexData;
         this.indexDataAddress = MemoryUtil.memAddress0(this.indexData);
      }
   }

   public void ensureLineCapacity() {
      this.ensureCapacity(2, 2);
   }

   public void ensureTriangleCapacity() {
      this.ensureCapacity(3, 3);
   }

   public void ensureQuadCapacity() {
      this.ensureCapacity(4, 6);
   }
}
