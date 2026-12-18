package dev.southside.utils.render;

import dev.southside.utils.MinecraftInstance;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3d;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.opengl.GL11;

public class WorldToScreen {
   public static final Vector3d cameraPosition = new Vector3d();
   public static final Vector3d negatedCameraPosition = new Vector3d();
   public static Matrix4f modelViewMatrix = new Matrix4f();
   public static Matrix4f projectionMatrix = new Matrix4f();
   public static Matrix4f positionMatrix = new Matrix4f();
   public static double scaleFactor;

   // A viewport belongs to the current render target, not necessarily the whole frame.
   // Capture it once per overlay pass, before projecting that pass's entities.
   public static final class Projection {
      private final int[] viewport = new int[4];
      private final int windowHeight = MinecraftInstance.client.getWindow().getScreenHeight();
      private final Vec3 camera = MinecraftInstance.client.getEntityRenderDispatcher().camera.position();
      private final double guiScale = scaleFactor;
      private final Matrix4f view = new Matrix4f(modelViewMatrix);
      private final Matrix4f projection = new Matrix4f(positionMatrix).mul(projectionMatrix);
      private final Vector4f eye = new Vector4f();
      private final Vector3f pixel = new Vector3f();

      public Projection() {
         GL11.glGetIntegerv(GL11.GL_VIEWPORT, viewport);
      }

      private void project(double x, double y, double z) {
         eye.set((float)(x - camera.x), (float)(y - camera.y), (float)(z - camera.z), 1.0F).mul(view);
         projection.project(eye.x, eye.y, eye.z, viewport, pixel);
      }

      public ScreenBounds box(double x, double y, double z, double halfWidth, double height) {
         double left = Double.POSITIVE_INFINITY, right = Double.NEGATIVE_INFINITY;
         double top = Double.POSITIVE_INFINITY, bottom = Double.NEGATIVE_INFINITY;
         int corners = halfWidth == 0.0 && height == 0.0 ? 1 : 8;
         for (int i = 0; i < corners; i++) {
            project((i & 2) == 0 ? x - halfWidth : x + halfWidth, (i & 1) == 0 ? y : y + height,
               (i & 4) == 0 ? z - halfWidth : z + halfWidth);
            double sx = pixel.x / guiScale, sy = (windowHeight - pixel.y) / guiScale;
            if (!(pixel.z >= 0.0F && pixel.z < 1.0F) || !Double.isFinite(sx) || !Double.isFinite(sy)) continue;
            left = Math.min(left, sx);
            right = Math.max(right, sx);
            top = Math.min(top, sy);
            bottom = Math.max(bottom, sy);
         }
         return Double.isFinite(left) ? new ScreenBounds(left, top, right, bottom) : null;
      }
   }

   public record ScreenBounds(double left, double top, double right, double bottom) {
      public double height() { return bottom - top; }
      public Vec2 labelAnchor() { return new Vec2((float)(left + (right - left) * 0.5), (float)(top - 2.0)); }
   }

   public static Vec3 worldToScreen(Vec3 worldPosition) {
      Projection pass = new Projection();
      pass.project(worldPosition.x, worldPosition.y, worldPosition.z);
      return new Vec3(pass.pixel.x / pass.guiScale, (pass.windowHeight - pass.pixel.y) / pass.guiScale, pass.pixel.z);
   }

   public static Vec2 getBoxScreenCenter(double x, double y, double z, double halfWidth, double height) {
      ScreenBounds bounds = new Projection().box(x, y, z, halfWidth, height);
      return bounds == null ? null : bounds.labelAnchor();
   }

   public static void updateMatrices(Matrix4f modelView, Matrix4f projection, Matrix4f position) {
      modelViewMatrix.set(modelView);
      projectionMatrix.set(projection);
      positionMatrix.set(position);
      cameraPosition.set(MinecraftInstance.client.gameRenderer.getMainCamera().position().toVector3f());
      negatedCameraPosition.set(cameraPosition);
      negatedCameraPosition.negate();
      scaleFactor = MinecraftInstance.client.getWindow().getGuiScale();
   }
}
