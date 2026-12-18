package dev.southside.utils;

import dev.southside.utils.types.Rotation;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;

public final class TrajectoryUtil implements MinecraftInstance {
   private static final int HISTORY_LENGTH = 5;
   private static final double GROUND_DRAG = 0.91;
   private static final double FALL_GRAVITY = 0.08;
   private static final Map<UUID, ArrayDeque<Vec3>> positionHistory = new HashMap<>();

   private TrajectoryUtil() {
   }

   public static void clearHistory() {
      positionHistory.clear();
   }

   public static Rotation getRotationTo(Vec3 target) {
      double playerX = client.player.getX();
      double eyeY = client.player.getY() + client.player.getEyeHeight(client.player.getPose());
      double playerZ = client.player.getZ();
      double deltaX = target.x - playerX;
      double deltaZ = target.z - playerZ;
      double deltaY = target.y + 1.0 - eyeY;
      double horizontalDistance = Math.sqrt(deltaX * deltaX + deltaZ * deltaZ);
      float yaw = (float) (Math.atan2(deltaZ, deltaX) * 180.0 / Math.PI) - 90.0F;
      float shotDistance = (float) horizontalDistance;
      float shotHeight = (float) deltaY;
      float launchSpeed = 1.0F;
      float gravity = 0.006F;
      float discriminant = launchSpeed * launchSpeed * launchSpeed * launchSpeed
         - gravity * (gravity * shotDistance * shotDistance + 2.0F * shotHeight * launchSpeed * launchSpeed);
      float pitch = -(float) Math.toDegrees(Math.atan(
         (launchSpeed * launchSpeed - Math.sqrt(discriminant)) / (gravity * shotDistance)));
      if (Float.isNaN(pitch)) {
         pitch = (float) (-Math.atan2(deltaY, horizontalDistance) * 180.0 / Math.PI);
      }

      return new Rotation(yaw, pitch);
   }

   public static void removeHistory(UUID entityId) {
      positionHistory.remove(entityId);
   }

   public static Vec3 getVelocity(LivingEntity entity) {
      ArrayDeque<Vec3> history = positionHistory.get(entity.getUUID());
      if (history != null && history.size() >= 2) {
         Vec3 first = history.peekFirst();
         Vec3 last = history.peekLast();
         int intervals = history.size() - 1;
         return new Vec3((last.x - first.x) / intervals, (last.y - first.y) / intervals, (last.z - first.z) / intervals);
      }
      return new Vec3(entity.getX() - entity.xo, entity.getY() - entity.yo, entity.getZ() - entity.zo);
   }

   public static Vec3 predictPosition(LivingEntity entity, int ticks, boolean checkWalls) {
      Vec3 velocity = getVelocity(entity);
      double x = entity.getX();
      double y = entity.getY();
      double z = entity.getZ();
      double velocityX = velocity.x;
      double velocityY = velocity.y;
      double velocityZ = velocity.z;
      boolean onGround = entity.onGround();

      for (int tick = 0; tick < ticks; tick++) {
         x += velocityX;
         z += velocityZ;
         if (onGround) {
            velocityX *= GROUND_DRAG;
            velocityZ *= GROUND_DRAG;
            if (velocityY <= 0.0) {
               velocityY = 0.0;
            }
         }

         y += velocityY;
         if (!onGround) {
            velocityY -= FALL_GRAVITY;
         }
      }

      Vec3 predicted = new Vec3(x, y, z);
      if (checkWalls && client.level != null) {
         Vec3 start = entity.position().add(0.0, entity.getBbHeight() / 2.0, 0.0);
         Vec3 end = predicted.add(0.0, entity.getBbHeight() / 2.0, 0.0);
         BlockHitResult hit = client.level.clip(new ClipContext(start, end, Block.COLLIDER, Fluid.NONE, client.player));
         if (hit.getType() == Type.BLOCK) {
            predicted = new Vec3(hit.getLocation().x, y, hit.getLocation().z);
         }
      }

      return predicted;
   }

   public static void recordPosition(LivingEntity entity) {
      ArrayDeque<Vec3> history = positionHistory.computeIfAbsent(entity.getUUID(), ignored -> new ArrayDeque<>());
      history.addLast(entity.position());
      while (history.size() > HISTORY_LENGTH) {
         history.removeFirst();
      }
   }
}
