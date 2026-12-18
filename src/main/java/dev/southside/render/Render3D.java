package dev.southside.render;

import dev.southside.utils.render.MeshBuilder;
import java.awt.Color;
import net.minecraft.world.phys.AABB;

public class Render3D {
   public static MeshBuilder quadBatch;
   public static MeshBuilder lineBatch;

   public static void boxLines(AABB box, Color color) {
      lineBatch.addBoxEdges(box, color);
   }

   public static void boxSides(AABB box, Color color) {
      quadBatch.addBoxFaces(box, color);
   }
}
