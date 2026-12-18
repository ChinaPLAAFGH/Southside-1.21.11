package dev.southside.utils.player;

import dev.southside.utils.raytrace.ClientRayTraceUtil;
import dev.southside.utils.types.Rotation;
import java.util.List;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class AimRotationUtil {
   private AimRotationUtil() {
   }

   public static float[] getRotationsTo(Vec3 origin, Vec3 target) {
      double deltaX = target.x - origin.x;
      double deltaY = target.y - origin.y;
      double deltaZ = target.z - origin.z;
      double horizontalDistance = Math.sqrt(deltaX * deltaX + deltaZ * deltaZ);
      float yaw = (float)(Math.toDegrees(Math.atan2(deltaZ, deltaX)) - 90.0);
      float pitch = (float)(-Math.toDegrees(Math.atan2(deltaY, horizontalDistance)));
      return new float[]{Mth.wrapDegrees(yaw), pitch};
   }

   public static Vec3 getUpperBodyCenter(Entity entity) {
      AABB bounds = entity.getBoundingBox();
      return new Vec3((bounds.minX + bounds.maxX) * 0.5,
         Mth.lerp(0.8, bounds.minY, bounds.maxY), (bounds.minZ + bounds.maxZ) * 0.5);
   }

   public static Vec3 getLowerBodyCenter(Entity entity) {
      AABB bounds = entity.getBoundingBox();
      return new Vec3((bounds.minX + bounds.maxX) * 0.5,
         Mth.lerp(0.15, bounds.minY, bounds.maxY), (bounds.minZ + bounds.maxZ) * 0.5);
   }

   public static Vec3 getCenter(Entity entity) {
      AABB bounds = entity.getBoundingBox();
      return new Vec3((bounds.minX + bounds.maxX) * 0.5,
         (bounds.minY + bounds.maxY) * 0.5, (bounds.minZ + bounds.maxZ) * 0.5);
   }

   public static Vec3 clampToBox(Vec3 point, AABB bounds) {
      return new Vec3(Mth.clamp(point.x, bounds.minX, bounds.maxX),
         Mth.clamp(point.y, bounds.minY, bounds.maxY), Mth.clamp(point.z, bounds.minZ, bounds.maxZ));
   }

   public static float getYawDifference(float firstYaw, float secondYaw) {
      return Math.abs(Mth.wrapDegrees(firstYaw - secondYaw));
   }

   public static Rotation toRotation(AimTarget target) {
      return new Rotation(target.targetYaw, target.pitch);
   }

   public static AimTarget findBestRotation(LocalPlayer player, Entity target, float tickDelta) {
      Vec3 eyePosition = ClientRayTraceUtil.eyePos;
      Vec3 closestPoint = clampToBox(eyePosition, target.getBoundingBox());
      List<Vec3> candidates = List.of(closestPoint, getUpperBodyCenter(target), getCenter(target), getLowerBodyCenter(target));
      Vec3 selectedPoint = closestPoint;
      float selectedScore = Float.MAX_VALUE;
      boolean foundVisible = false;
      float playerYaw = player.getViewYRot(tickDelta);
      float playerPitch = player.getViewXRot(tickDelta);

      for (Vec3 point : candidates) {
         float[] angles = getRotationsTo(eyePosition, point);
         boolean visible = ClientRayTraceUtil.overBox(angles[0], angles[1], 3.0, target.getBoundingBox());
         float score = getYawDifference(playerYaw, angles[0]) + Math.abs(playerPitch - angles[1]);
         if (visible) {
            if (!foundVisible || score < selectedScore) {
               foundVisible = true;
               selectedScore = score;
               selectedPoint = point;
            }
         } else if (!foundVisible && score < selectedScore) {
            selectedScore = score;
            selectedPoint = point;
         }
      }

      float[] angles = getRotationsTo(eyePosition, selectedPoint);
      return new AimTarget(angles[0], angles[1], selectedPoint, foundVisible,
         getYawDifference(angles[0], playerYaw), Math.abs(angles[1] - playerPitch));
   }

   public static final class AimTarget {
      public final float targetYaw;
      public final float pitch;
      public final Vec3 point;
      public final boolean visible;
      public final float yawDiff;
      public final float pitchDiff;

      public AimTarget(float targetYaw, float pitch, Vec3 point, boolean visible, float yawDiff, float pitchDiff) {
         this.targetYaw = targetYaw;
         this.pitch = pitch;
         this.point = point;
         this.visible = visible;
         this.yawDiff = yawDiff;
         this.pitchDiff = pitchDiff;
      }
   }
}
