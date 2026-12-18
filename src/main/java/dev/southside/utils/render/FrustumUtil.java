package dev.southside.utils.render;

import dev.southside.mixin.accessors.WorldRendererAccessor;
import dev.southside.utils.MinecraftInstance;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class FrustumUtil {
   public static Frustum getFrustum() {
      return ((WorldRendererAccessor)MinecraftInstance.client.levelRenderer).getFrustum();
   }

   private FrustumUtil() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }

   public static boolean isEntityVisible(Entity entity) {
      Vec3 cameraPosition = MinecraftInstance.client.gameRenderer.getMainCamera().position();
      return (isBoxVisible(entity.getBoundingBox()) || entity.shouldRender(cameraPosition.x, cameraPosition.y, cameraPosition.z));
   }

   public static boolean isBoxVisible(AABB box) {
      Camera camera = MinecraftInstance.client.gameRenderer.getMainCamera();
      Frustum frustum = getFrustum();
      frustum.prepare(camera.position().x, camera.position().y, camera.position().z);
      return frustum.isVisible(box);
   }

   public static Vec3 getCameraRelativePosition(float startX, float startY, float startZ, float endX, float endY, float endZ) {
      float tickDelta = MinecraftInstance.client.getDeltaTracker().getGameTimeDeltaPartialTick(false);
      double relativeX = (double)(startX + (endX - startX) * tickDelta) - MinecraftInstance.client.getEntityRenderDispatcher().camera.position().x();
      double relativeY = (double)(startY + (endY - startY) * tickDelta) - MinecraftInstance.client.getEntityRenderDispatcher().camera.position().y();
      double relativeZ = (double)(startZ + (endZ - startZ) * tickDelta) - MinecraftInstance.client.getEntityRenderDispatcher().camera.position().z();
      return new Vec3(relativeX, relativeY, relativeZ);
   }
}
