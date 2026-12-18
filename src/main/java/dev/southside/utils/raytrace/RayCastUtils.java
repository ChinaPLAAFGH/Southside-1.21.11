package dev.southside.utils.raytrace;

import dev.southside.utils.MinecraftInstance;
import dev.southside.utils.types.Rotation;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

public class RayCastUtils implements MinecraftInstance {

   public static BlockHitResult raycast(double distance, Rotation rotation, boolean includeFluids, float tickDelta) {
      Entity camera = client.getCameraEntity();
      if (camera == null || client.player == null || client.level == null) {
         return null;
      }
      Vec3 start = client.player.getEyePosition(tickDelta);
      Vec3 direction = getRotationVector(rotation.pitch, rotation.yaw);
      Vec3 end = start.add(direction.x * distance, direction.y * distance, direction.z * distance);
      return client.level.clip(new ClipContext(start, end, Block.OUTLINE, includeFluids ? Fluid.ANY : Fluid.NONE, camera));
   }
   public static boolean raycastMatchesBlock(Level world, Player player, Rotation rotation, Direction targetFace, BlockPos targetPos, boolean requireFace) {
      Vec3 origin = player.getEyePosition(1.0F);
      float pitch = rotation.getPitch();
      float yaw = rotation.getYaw();
      float shiftedYawRadians = (float)Math.toRadians(-yaw - 180.0F);
      float negativePitchRadians = (float)Math.toRadians(-pitch);
      float directionX = Mth.cos(negativePitchRadians) * Mth.sin(shiftedYawRadians);
      float directionY = Mth.sin(negativePitchRadians);
      float directionZ = Mth.cos(negativePitchRadians) * Mth.cos(shiftedYawRadians);
      Vec3 rayDirection = new Vec3((double)directionX, (double)directionY, (double)directionZ).normalize();
      Vec3 end = origin.add(rayDirection.scale(4.5));
      BlockHitResult hit = world.clip(new ClipContext(origin, end, Block.OUTLINE, Fluid.NONE, player));
      if (hit == null || hit.getType() != Type.BLOCK) {
         return false;
      } else if (!hit.getBlockPos().equals(targetPos)) {
         return false;
      } else {
         return (!requireFace || hit.getDirection().equals(targetFace));
      }
   }

   public static HitResult raycastFromRotation(Rotation rotation, double maxDistance, float extraMargin, Entity viewEntity, boolean ignoreBlockLimit, float predictionFactor, float tickDelta) {
      if (viewEntity != null && client.level != null) {
         float pitch = rotation.getPitch();
         float yaw = rotation.getYaw();
         Vec3 blockTraceOrigin = viewEntity.getEyePosition(tickDelta);
         float yawRadians = yaw * (float) (Math.PI / 180.0);
         float negativePitchRadians = -pitch * (float) (Math.PI / 180.0);
         float pitchCos = Mth.cos(negativePitchRadians);
         float pitchSin = Mth.sin(negativePitchRadians);
         float yawCos = Mth.cos(yawRadians);
         float yawSin = Mth.sin(yawRadians);
         Vec3 blockTraceDirection = new Vec3((double)(pitchSin * yawCos), (double)(-yawSin), (double)(pitchCos * yawCos));
         Vec3 blockTraceEnd = blockTraceOrigin.add(blockTraceDirection.x * maxDistance, blockTraceDirection.y * maxDistance, blockTraceDirection.z * maxDistance);
         HitResult hitResult = viewEntity.level().clip(new ClipContext(blockTraceOrigin, blockTraceEnd, Block.OUTLINE, Fluid.NONE, viewEntity));
         double entityDistanceLimit = maxDistance;
         Vec3 entityTraceOrigin = viewEntity.getEyePosition(tickDelta);
         if (hitResult != null && hitResult.getType() == Type.BLOCK && !ignoreBlockLimit) {
            entityDistanceLimit = hitResult.getLocation().distanceTo(entityTraceOrigin);
         }

         float entityYaw = rotation.getYaw();
         float entityPitch = rotation.getPitch();
         float entityYawRadians = entityYaw * (float) (Math.PI / 180.0);
         float negativeEntityPitchRadians = -entityPitch * (float) (Math.PI / 180.0);
         float entityPitchCos = Mth.cos(negativeEntityPitchRadians);
         float entityPitchSin = Mth.sin(negativeEntityPitchRadians);
         float entityYawCos = Mth.cos(entityYawRadians);
         float entityYawSin = Mth.sin(entityYawRadians);
         Vec3 entityTraceDirection = new Vec3((double)(entityPitchSin * entityYawCos), (double)(-entityYawSin), (double)(entityPitchCos * entityYawCos));
         Vec3 entityTraceEnd = entityTraceOrigin.add(entityTraceDirection.x * maxDistance, entityTraceDirection.y * maxDistance, entityTraceDirection.z * maxDistance);
         Entity selectedEntity = null;
         Vec3 selectedPoint = null;
         List<Entity> entities = client.level
            .getEntities(
               viewEntity,
               viewEntity.getBoundingBox().expandTowards(entityTraceDirection.x * maxDistance, entityTraceDirection.y * maxDistance, entityTraceDirection.z * maxDistance).inflate(1.0),
               EntitySelector.NO_CREATIVE_OR_SPECTATOR.and(Entity::isPickable)
            );
         double selectedDistance = entityDistanceLimit;

         for (Entity candidate : entities) {
            if (!candidate.getUUID().equals(client.player.getUUID())) {
               float expandedMargin = candidate.getPickRadius() + extraMargin;
               AABB candidateBounds = candidate.getBoundingBox().inflate((double)expandedMargin);
               if (predictionFactor != 0.0F) {
                  candidateBounds = candidateBounds.move(
                     (candidate.getX() - candidate.xo) * (double)predictionFactor, (candidate.getY() - candidate.yo) * (double)predictionFactor, (candidate.getZ() - candidate.zo) * (double)predictionFactor
                  );
               }

               Optional intersection = candidateBounds.clip(entityTraceOrigin, entityTraceEnd);
               BlockHitResult candidateHit = null;
               if (intersection.isPresent()) {
                  Vec3 intersectionPoint = (Vec3)intersection.get();
                  candidateHit = new BlockHitResult(intersectionPoint, Direction.getApproximateNearest(entityTraceDirection.x, entityTraceDirection.y, entityTraceDirection.z), BlockPos.containing(intersectionPoint), false);
               }

               if (candidateBounds.contains(entityTraceOrigin)) {
                  if (selectedDistance >= 0.0) {
                     selectedEntity = candidate;
                     Vec3 insideHitPoint = candidateHit == null ? entityTraceOrigin : candidateHit.getLocation();

                     selectedPoint = insideHitPoint;
                     selectedDistance = 0.0;
                  }
               } else if (candidateHit != null) {
                  double candidateDistance = entityTraceOrigin.distanceTo(candidateHit.getLocation());
                  if (candidateDistance < selectedDistance || selectedDistance == 0.0) {
                     selectedEntity = candidate;
                     selectedPoint = candidateHit.getLocation();
                     selectedDistance = candidateDistance;
                  }
               }
            }
         }

         if (selectedEntity != null && (selectedDistance < entityDistanceLimit || hitResult == null)) {
            hitResult = new EntityHitResult(selectedEntity, selectedPoint);
         }

         return (HitResult)hitResult;
      } else {
         return null;
      }
   }

   public static BlockHitResult raycastBlockFromRotation(double maxDistance, Rotation rotation, BlockPos position, BlockState blockState) {
      Entity cameraEntity = client.getCameraEntity();
      if (cameraEntity == null) {
         return null;
      } else {
         Vec3 eyePos = cameraEntity.getEyePosition();
         float negativeYawCos = Mth.cos(-rotation.yaw * (float) (Math.PI / 180.0));
         float negativeYawSin = Mth.sin(-rotation.yaw * (float) (Math.PI / 180.0));
         float pitchCos = Mth.cos(rotation.pitch * (float) (Math.PI / 180.0));
         float pitchSin = Mth.sin(rotation.pitch * (float) (Math.PI / 180.0));
         Vec3 rayDirection = new Vec3((double)(negativeYawSin * pitchCos), (double)(-pitchSin), (double)(negativeYawCos * pitchCos));
         Vec3 end = eyePos.add(rayDirection.x * maxDistance, rayDirection.y * maxDistance, rayDirection.z * maxDistance);
         return client.level.clipWithInteractionOverride(eyePos, end, position, blockState.getShape(client.level, position, CollisionContext.of(client.player)), blockState);
      }
   }

   public static boolean isAttackableTarget(Entity excludedEntity, Entity candidate) {
      return candidate != excludedEntity && EntitySelector.NO_SPECTATORS.test(candidate) && candidate.isPickable();
   }

   public static HitResult raycastEntitiesFromPlayer(Rotation rotation, double maxDistance) {
      float extraMargin = 0.0F;
      return raycastEntitiesOrBlock(rotation, maxDistance, extraMargin, client.player);
   }

   public static boolean hasLineOfSight(Entity sourceEntity, Entity target, Rotation rotation, double maxDistance, double fallbackDistance) {
      Vec3 eyePos = sourceEntity.getEyePosition();
      float negativeYawCos = Mth.cos(-rotation.yaw * (float) (Math.PI / 180.0));
      float negativeYawSin = Mth.sin(-rotation.yaw * (float) (Math.PI / 180.0));
      float pitchCos = Mth.cos(rotation.pitch * (float) (Math.PI / 180.0));
      float pitchSin = Mth.sin(rotation.pitch * (float) (Math.PI / 180.0));
      Vec3 rayDirection = new Vec3((double)(negativeYawSin * pitchCos), (double)(-pitchSin), (double)(negativeYawCos * pitchCos));
      double maxDistanceSquared = maxDistance * maxDistance;
      double fallbackDistanceSquared = fallbackDistance * fallbackDistance;
      Vec3 end = eyePos.add(rayDirection.x * maxDistance, rayDirection.y * maxDistance, rayDirection.z * maxDistance);
      AABB searchBounds = sourceEntity.getBoundingBox().expandTowards(rayDirection.scale(maxDistance)).inflate(1.0, 1.0, 1.0);
      EntityHitResult hit = ProjectileUtil.getEntityHitResult(sourceEntity, eyePos, end, searchBounds, candidate -> isSpecificEntityHittable(target, candidate), maxDistanceSquared);
      if (hit == null) {
         return false;
      } else {
         double hitDistanceSquared = eyePos.distanceToSqr(hit.getLocation());
         if (hitDistanceSquared <= maxDistanceSquared) {
            Vec3 hitPoint = hit.getLocation();
            boolean unobstructed = client.level.clip(new ClipContext(eyePos, hitPoint, Block.OUTLINE, Fluid.NONE, client.player)).getType() == Type.MISS;

            if (unobstructed) {
               return true;
            }
         }

         return hitDistanceSquared <= fallbackDistanceSquared;
      }
   }

   public static HitResult raycastFromYawPitch(double maxDistance, float yaw, float pitch) {
      if (client.player != null && client.level != null) {
         Vec3 origin = client.player.getEyePosition(1.0F);
         Rotation rotation = new Rotation(yaw, pitch);
         float shiftedYawCos = (float)Math.cos(-rotation.getYaw() * (float) (Math.PI / 180.0) - (float) Math.PI);
         float shiftedYawSin = (float)Math.sin(-rotation.getYaw() * (float) (Math.PI / 180.0) - (float) Math.PI);
         float negativePitchCos = (float)(-Math.cos(-rotation.getPitch() * (float) (Math.PI / 180.0)));
         float pitchSin = (float)Math.sin(-rotation.getPitch() * (float) (Math.PI / 180.0));
         Vec3 rayDirection = new Vec3((double)(shiftedYawSin * negativePitchCos), (double)pitchSin, (double)(shiftedYawCos * negativePitchCos));
         Vec3 end = origin.add(rayDirection.x * maxDistance, rayDirection.y * maxDistance, rayDirection.z * maxDistance);
         return client.level.clip(new ClipContext(origin, end, Block.OUTLINE, Fluid.NONE, client.player));
      } else {
         return null;
      }
   }

   public static BlockHitResult raycastBlock(Vec3 origin, Vec3 end) {
      BlockHitResult hit = client.level.clip(new ClipContext(origin, end, Block.COLLIDER, Fluid.ANY, client.player));
      return hit != null && hit.getType() == Type.BLOCK ? hit : null;
   }

   public static HitResult raycastEntitiesOrBlock(Rotation rotation, double maxDistance, float extraMargin, Entity viewEntity) {
      if (viewEntity != null && client.level != null) {
         float tickDelta = client.getDeltaTracker().getGameTimeDeltaPartialTick(false);
         Vec3 origin = viewEntity.getEyePosition(tickDelta);
         float shiftedYawCos = (float)Math.cos(-rotation.getYaw() * (float) (Math.PI / 180.0) - (float) Math.PI);
         float shiftedYawSin = (float)Math.sin(-rotation.getYaw() * (float) (Math.PI / 180.0) - (float) Math.PI);
         float negativePitchCos = (float)(-Math.cos(-rotation.getPitch() * (float) (Math.PI / 180.0)));
         float pitchSin = (float)Math.sin(-rotation.getPitch() * (float) (Math.PI / 180.0));
         Vec3 rayDirection = new Vec3((double)(shiftedYawSin * negativePitchCos), (double)pitchSin, (double)(shiftedYawCos * negativePitchCos));
         Vec3 end = origin.add(rayDirection.x * maxDistance, rayDirection.y * maxDistance, rayDirection.z * maxDistance);
         double searchRadius = maxDistance + (double)extraMargin;
         AABB searchBounds = new AABB(origin.x - searchRadius, origin.y - searchRadius, origin.z - searchRadius, origin.x + searchRadius, origin.y + searchRadius, origin.z + searchRadius);
         List<Entity> entities = client.level.getEntitiesOfClass(Entity.class, searchBounds, filteredEntity -> isAttackableTarget(viewEntity, filteredEntity));
         Entity selectedEntity = null;
         Vec3 selectedPoint = null;
         double selectedDistanceSquared = maxDistance * maxDistance;

         for (Entity candidate : entities) {
            AABB candidateBounds = candidate.getBoundingBox().inflate((double)extraMargin);
            Optional intersection = candidateBounds.clip(origin, end);
            if (intersection.isPresent()) {
               Vec3 hitPoint = (Vec3)intersection.get();
               double candidateDistanceSquared = origin.distanceToSqr(hitPoint);
               if (candidateDistanceSquared < selectedDistanceSquared) {
                  selectedDistanceSquared = candidateDistanceSquared;
                  selectedEntity = candidate;
                  selectedPoint = hitPoint;
               }
            }
         }

         return (HitResult)(selectedEntity != null
            ? new EntityHitResult(selectedEntity, selectedPoint)
            : client.level.clip(new ClipContext(origin, end, Block.OUTLINE, Fluid.NONE, viewEntity)));
      } else {
         return null;
      }
   }

   public static boolean isSpecificEntityHittable(Entity target, Entity candidate) {
      return !candidate.isSpectator() && candidate.isPickable() && candidate == target;
   }

   public static Vec3 getRotationVector(float pitch, float yaw) {
      float pitchRadians = pitch * (float) (Math.PI / 180.0);
      float negativeYawRadians = -yaw * (float) (Math.PI / 180.0);
      float yawCos = Mth.cos(negativeYawRadians);
      float yawSin = Mth.sin(negativeYawRadians);
      float pitchCos = Mth.cos(pitchRadians);
      float pitchSin = Mth.sin(pitchRadians);
      return new Vec3((double)(yawSin * pitchCos), (double)(-pitchSin), (double)(yawCos * pitchCos));
   }

   public static boolean raycastHitsBlockFace(Vec3 origin, Vec3 end, BlockPos position, Direction face, Double maxDistance) {
      BlockHitResult hit = client.level.clip(new ClipContext(origin, end, Block.OUTLINE, Fluid.NONE, client.player));
      if (hit.getType() == Type.BLOCK && (face == null || hit.getDirection() == face)) {
         return maxDistance != null && hit.getLocation().distanceToSqr(origin) > maxDistance * maxDistance ? false : hit.getBlockPos().equals(position);
      } else {
         return false;
      }
   }

   public static boolean isHittable(Entity entity) {
      return !entity.isSpectator() && entity.isPickable();
   }

   @FunctionalInterface
   public interface BooleanCondition {
      boolean getAsBoolean();
   }
}
