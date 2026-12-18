package dev.southside.utils.player;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class EntityReachCheck {
   public static double distanceToBox(Player player, Entity target) {
      Vec3 eyePos = player.getEyePosition();
      AABB targetBounds = target.getBoundingBox();
      double eyeX = eyePos.x;
      double eyeY = eyePos.y;
      double eyeZ = eyePos.z;
      double minX = targetBounds.minX;
      double minY = targetBounds.minY;
      double minZ = targetBounds.minZ;
      double maxX = targetBounds.maxX;
      double maxY = targetBounds.maxY;
      double maxZ = targetBounds.maxZ;
      double closestX = Math.max(minX, Math.min(eyeX, maxX));
      double closestY = Math.max(minY, Math.min(eyeY, maxY));
      double closestZ = Math.max(minZ, Math.min(eyeZ, maxZ));
      Vec3 closestPoint = new Vec3(closestX, closestY, closestZ);
      return eyePos.distanceTo(closestPoint);
   }
}
