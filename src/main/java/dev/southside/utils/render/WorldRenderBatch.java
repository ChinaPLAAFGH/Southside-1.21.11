package dev.southside.utils.render;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.southside.render.Render3D;

import java.awt.Color;

public class WorldRenderBatch {
   private static MultisampleFramebuffer.DrawScope frame;

   /** Keep one target across all batch flushes and immediate draws, including interleaved effects. */
   public static void renderFrame(PoseStack matrices, Runnable collect) {
      if (frame != null) throw new IllegalStateException("Nested world overlay frame");
      try (var scope = new MultisampleFramebuffer.DrawScope()) {
         frame = scope;
         begin(matrices);
         collect.run();
         end();
         scope.resolve();
      } finally {
         frame = null;
         // A failed listener/flush must not leave a builder open for the following frame.
         if (Render3D.quadBatch.isBuilding()) Render3D.quadBatch.end();
         if (Render3D.lineBatch.isBuilding()) Render3D.lineBatch.end();
         Render3D.quadBatch.disableWorldSpace();
         Render3D.lineBatch.disableWorldSpace();
      }
   }

   static void prepareDrawTarget() {
      if (frame != null) frame.prepare(null);
   }

   public static void begin(PoseStack matrixStack) {
      Render3D.quadBatch.enableWorldSpace();
      Render3D.lineBatch.enableWorldSpace();
      Render3D.quadBatch.setMatrixStack(matrixStack);
      Render3D.lineBatch.setMatrixStack(matrixStack);
      Render3D.quadBatch.begin();
      Render3D.lineBatch.begin();
   }

   public static void end() {
      if (Render3D.quadBatch.getIndexCount() != 0 || Render3D.lineBatch.getIndexCount() != 0) prepareDrawTarget();
      Render3D.quadBatch.draw();
      Render3D.lineBatch.draw();
      Render3D.quadBatch.disableWorldSpace();
      Render3D.lineBatch.disableWorldSpace();
   }

   public static void addLine(double startX, double startY, double startZ, double endX, double endY, double endZ, Color color) {
      Render3D.lineBatch
         .addLine(
            Render3D.lineBatch.addVertex(startX, startY, startZ).color(color).vertex(), Render3D.lineBatch.addVertex(endX, endY, endZ).color(color).vertex()
         );
   }
}
