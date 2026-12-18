package dev.southside.utils.rotation;

import dev.southside.utils.player.AimPoint;
import dev.southside.utils.raytrace.RayCastUtils;

import dev.southside.Southside;
import dev.southside.event.Stage;
import dev.southside.orbit.EventHandler;
import dev.southside.event.events.ConnectionPacketEvent;
import dev.southside.event.events.TickEvent;
import dev.southside.event.events.StrafeEvent;
import dev.southside.event.events.JumpEvent;
import dev.southside.event.events.MotionEvent;
import dev.southside.event.events.RotationEvent;
import dev.southside.module.impl.movement.StrafeFix;
import dev.southside.utils.MinecraftInstance;
import dev.southside.utils.misc.Pair;
import dev.southside.utils.math.RandomUtils;
import dev.southside.utils.types.Rotation;
import dev.southside.utils.math.Vec2f;
import dev.southside.utils.math.Vec3;
import dev.southside.utils.raytrace.ClientRayTraceUtil;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.Vec3i;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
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
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

public class RotationUtils implements MinecraftInstance {
   public static Rotation rotation;
   public static Rotation lastRotation;
   public static Rotation serverRotation;
   public static MoveFixMode strafeFixMode;
   public static List<Pair<Rotation, Integer>> rotationList = new ArrayList<>();
   public static RotationEvent rotationEvent = new RotationEvent(false);
   public static ThreadLocalRandom random = ThreadLocalRandom.current();

   public static void choose() {
      if (client.player == null) {
         return;
      }
      if (lastRotation == null) {
         lastRotation = new Rotation(client.player.getYRot(), client.player.getXRot());
      }
      if (serverRotation == null) {
         serverRotation = new Rotation(client.player.getYRot(), client.player.getXRot());
      }
      rotationEvent.setDisableRotation(false);
      Southside.INSTANCE.getEventBus().call(rotationEvent);
      if (rotationList.isEmpty()) {
         setRotation(null);
      }
      rotation = rotationEvent.isDisableRotation() ? null : getRandomRotation(rotationList);
      rotationList.clear();
   }

   public static boolean accepted(int priority) {
      return priority >= rotationList.stream().mapToInt(Pair::getSecond).max().orElse(Integer.MIN_VALUE);
   }

   public static void setRotation(Rotation angles, int priority) {
      rotationList.add(new Pair<>(angles, priority));
   }

   public static void setRotation(Rotation angles, int priority, MoveFixMode mode) {
      setRotation(angles, priority);
      strafeFixMode = mode;
   }

   public static void setRotation(Rotation angles) {
      setRotation(angles, Priority.Lower);
      strafeFixMode = Southside.INSTANCE.getModuleManager().getModuleByClass(StrafeFix.class).resolveMoveFixMode();
   }

   public static void setRotationDirectly(Rotation angles, MoveFixMode mode) {
      rotation = angles;
      strafeFixMode = mode;
   }

   public static double yawDiffDirectly(float yaw, float referenceYaw) {
      double difference = yaw - referenceYaw;
      return ((difference + 180.0) % 360.0 + 360.0) % 360.0 - 180.0;
   }

   public static double normalizeYawDiff(float yaw, float referenceYaw) {
      return Math.abs(yawDiffDirectly(yaw, referenceYaw));
   }

   public static float smooth(float difference, float limit) {
      return clampAngleOffset(difference, limit);
   }

   public static void applyYawToRenderState(AvatarRenderState renderState, float tickDelta) {
      applyBodyYawToRenderState(renderState, tickDelta);
   }

   public static void applyYawToBlendArgs(Args args) {
      applyYawToBlendArgs2(args);
   }

   public static boolean isValidEntityTarget(Entity entity) {
      return !entity.isSpectator() && entity.canBeCollidedWith(client.player);
   }

   public static List<net.minecraft.world.phys.Vec3> sampleBoxPoints(AABB box) {
      ArrayList<net.minecraft.world.phys.Vec3> points = new ArrayList<>();
      points.add(box.getCenter());
      points.add(new net.minecraft.world.phys.Vec3(box.getCenter().x, box.maxY, box.getCenter().z));
      points.add(new net.minecraft.world.phys.Vec3(box.getCenter().x, box.minY, box.getCenter().z));

      for (double cornerX : new double[]{box.minX, box.maxX}) {
         for (double cornerY : new double[]{box.minY, box.maxY}) {
            for (double cornerZ : new double[]{box.minZ, box.maxZ}) {
               points.add(new net.minecraft.world.phys.Vec3(cornerX, cornerY, cornerZ));
            }
         }
      }

      for (int sampleIndex = 0; sampleIndex < 10; sampleIndex++) {
         double sampleX = box.minX + Math.random() * (box.maxX - box.minX);
         double sampleY = box.minY + Math.random() * (box.maxY - box.minY);
         double sampleZ = box.minZ + Math.random() * (box.maxZ - box.minZ);
         points.add(new net.minecraft.world.phys.Vec3(sampleX, sampleY, sampleZ));
      }

      return points;
   }

   public static AimPoint findBestAimPoint(BlockPos targetBlock) {
      if (targetBlock == null) {
         return null;
      } else {
         AimPoint bestAimPoint = null;

         for (double sampleOffsetX = 0.1; sampleOffsetX < 0.9; sampleOffsetX += 0.1) {
            for (double sampleOffsetY = 0.1; sampleOffsetY < 0.9; sampleOffsetY += 0.1) {
               for (double sampleOffsetZ = 0.1; sampleOffsetZ < 0.9; sampleOffsetZ += 0.1) {
                  net.minecraft.world.phys.Vec3 eyePosition = new net.minecraft.world.phys.Vec3(
                     client.player.getX(),
                     client.player.getBoundingBox().minY + (double)client.player.getEyeHeight(client.player.getPose()),
                     client.player.getZ()
                  );
                  net.minecraft.world.phys.Vec3 samplePosition = new net.minecraft.world.phys.Vec3((double)targetBlock.getX() + sampleOffsetX, (double)targetBlock.getY() + sampleOffsetY, (double)targetBlock.getZ() + sampleOffsetZ);
                  double sampleDistance = eyePosition.distanceTo(samplePosition);
                  double deltaX = samplePosition.x - eyePosition.x;
                  double deltaY = samplePosition.y - eyePosition.y;
                  double deltaZ = samplePosition.z - eyePosition.z;
                  double horizontalDistance = Math.sqrt(deltaX * deltaX + deltaZ * deltaZ);
                  Rotation sampleRotation = new Rotation(
                     Mth.wrapDegrees((float)Math.toDegrees(Math.atan2(deltaZ, deltaX)) - 90.0F),
                     Mth.wrapDegrees((float)(-Math.toDegrees(Math.atan2(deltaY, horizontalDistance))))
                  );
                  Rotation workingRotation = sampleRotation;
                  float samplePitch = workingRotation.pitch;
                  float sampleYaw = workingRotation.yaw;
                  float pitchRadians = samplePitch * (float) (Math.PI / 180.0);
                  float negativeYawRadians = -sampleYaw * (float) (Math.PI / 180.0);
                  float yawCos = Mth.cos(negativeYawRadians);
                  float yawSin = Mth.sin(negativeYawRadians);
                  float pitchCos = Mth.cos(pitchRadians);
                  float pitchSin = Mth.sin(pitchRadians);
                  net.minecraft.world.phys.Vec3 lookDirection = new net.minecraft.world.phys.Vec3((double)(yawSin * pitchCos), (double)(-pitchSin), (double)(yawCos * pitchCos));
                  net.minecraft.world.phys.Vec3 rayEnd = eyePosition.add(lookDirection.x * sampleDistance, lookDirection.y * sampleDistance, lookDirection.z * sampleDistance);
                  BlockHitResult blockHit = client.level.clip(new ClipContext(eyePosition, rayEnd, Block.COLLIDER, Fluid.NONE, client.player));
                  if (blockHit.getType() == Type.BLOCK) {
                     AimPoint candidateAimPoint = new AimPoint(samplePosition, sampleRotation);
                     if (bestAimPoint != null) {
                        Rotation candidateRotation = candidateAimPoint.rotation();
                        workingRotation = candidateRotation;
                        double candidateScore;
                        if (lastRotation == null) {
                           candidateScore = 0.0;
                        } else {
                           Rotation previousForCandidate = lastRotation;
                           Rotation candidateForScore = workingRotation;
                           float candidateYaw = candidateForScore.yaw;
                           float previousCandidatePitch = previousForCandidate.getPitch();
                           float copiedCandidateYaw = candidateYaw;
                           candidateScore = Math.hypot((double)(((copiedCandidateYaw - previousCandidatePitch) % 360.0F + 540.0F) % 360.0F - 180.0F), (double)(candidateForScore.pitch - previousForCandidate.getYaw()));
                        }

                        Rotation bestRotation = bestAimPoint.rotation();
                        Double boxedCandidateScore = candidateScore;
                        workingRotation = bestRotation;
                        double bestScore;
                        if (lastRotation == null) {
                           bestScore = 0.0;
                        } else {
                           Rotation previousForBest = lastRotation;
                           Rotation bestForScore = workingRotation;
                           float bestYaw = bestForScore.yaw;
                           float previousBestPitch = previousForBest.getPitch();
                           float copiedBestYaw = bestYaw;
                           bestScore = Math.hypot((double)(((copiedBestYaw - previousBestPitch) % 360.0F + 540.0F) % 360.0F - 180.0F), (double)(bestForScore.pitch - previousForBest.getYaw()));
                        }

                        Double boxedBestScore = bestScore;
                        if (!(boxedCandidateScore < boxedBestScore)) {
                           continue;
                        }
                     }

                     bestAimPoint = candidateAimPoint;
                  }
               }
            }
         }

         return bestAimPoint;
      }
   }

   public static Rotation getRotationToFace(BlockPos position, Direction face) {
      double targetX = (double)position.getX() + 0.5 + (double)face.getStepX() * 0.5;
      double targetY = (double)position.getY() + 0.5 + (double)face.getStepY() * 0.5;
      double targetZ = (double)position.getZ() + 0.5 + (double)face.getStepZ() * 0.5;
      double eyeX = client.player.getX();
      double eyeY = client.player.getY() + (double)client.player.getEyeHeight(client.player.getPose());
      double eyeZ = client.player.getZ();
      double deltaX = targetX - eyeX;
      double deltaY = targetY - eyeY;
      double deltaZ = targetZ - eyeZ;
      double horizontalDistance = Math.sqrt(deltaX * deltaX + deltaZ * deltaZ);
      float yaw = (float)(Math.toDegrees(Math.atan2(deltaZ, deltaX)) - 90.0);
      float pitch = (float)(-Math.toDegrees(Math.atan2(deltaY, horizontalDistance)));
      return new Rotation(yaw, pitch);
   }

   public static boolean hasPriority(int priority, Pair<Rotation, Integer> candidate) {
      return candidate.getSecond() == priority;
   }

   public static Rotation getRotationSafely() {
      if (rotation != null) {
         return rotation;
      }
      LocalPlayer player = client.player;
      return player == null ? new Rotation(0.0F, 0.0F) : new Rotation(player.getYRot(), player.getXRot());
   }

   public static Rotation getPlayerRotationToPoint(net.minecraft.world.phys.Vec3 target) {
      LocalPlayer player = Minecraft.getInstance().player;
      if (player == null) {
         return new Rotation(0.0F, 0.0F);
      }
      net.minecraft.world.phys.Vec3 eyePosition = new net.minecraft.world.phys.Vec3(player.getX(), player.getEyeY(), player.getZ());
      return getRotationFromOffset(target.subtract(eyePosition));
   }

   private static Rotation getRotationFromOffset(net.minecraft.world.phys.Vec3 offset) {
      double horizontalDistance = Mth.length(offset.x, offset.z);
      float yaw = (float)(Mth.atan2(offset.z, offset.x) * (180.0 / Math.PI)) - 90.0F;
      float pitch = (float)(-(Mth.atan2(offset.y, horizontalDistance) * (180.0 / Math.PI)));
      return new Rotation(yaw, pitch);
   }

   public static Rotation getRotationToEntity(Entity target) {
      if (target != null && client.player != null) {
         double deltaX = target.getX() - client.player.getX();
         double deltaZ = target.getZ() - client.player.getZ();
         double targetEyeHeight = (double)target.getEyeHeight(target.getPose());
         double playerEyeHeight = (double)client.player.getEyeHeight(client.player.getPose());
         double deltaY = target.getY() + targetEyeHeight * 0.9 - (client.player.getY() + playerEyeHeight);
         double horizontalDistance = Math.sqrt(deltaX * deltaX + deltaZ * deltaZ);
         float targetYaw = (float)Math.toDegrees(Math.atan2(deltaZ, deltaX)) - 90.0F;
         float targetPitch = (float)(-Math.toDegrees(Math.atan2(deltaY, horizontalDistance)));
         return new Rotation(
            client.player.getYRot() + Mth.wrapDegrees(targetYaw - client.player.getYRot()),
            client.player.getXRot() + Mth.wrapDegrees(targetPitch - client.player.getXRot())
         );
      } else {
         return null;
      }
   }

   public static Rotation getRotationToEntityPredictive(Entity target) {
      double targetDistance = (double)client.player.distanceTo(target);
      double predictedX = target.getX() + (target.getX() - target.xOld) * targetDistance * 0.8;
      double predictedZ = target.getZ() + (target.getZ() - target.zOld) * targetDistance * 0.8;
      double deltaX = predictedX - client.player.getX();
      double deltaZ = predictedZ - client.player.getZ();
      double deltaY = target.getY() + 1.0 - (client.player.getY() + (double)client.player.getEyeHeight(client.player.getPose()));
      double horizontalDistance = Math.sqrt(deltaX * deltaX + deltaZ * deltaZ);
      float yaw = (float)(Math.atan2(deltaZ, deltaX) * 180.0 / Math.PI) - 90.0F;
      float floatHorizontalDistance = (float)horizontalDistance;
      float floatDeltaY = (float)deltaY;
      float launchSpeed = 1.0F;
      float heightDelta = floatDeltaY;
      float horizontalRange = floatHorizontalDistance;
      float gravity = 0.006F;
      float discriminant = launchSpeed * launchSpeed * launchSpeed * launchSpeed - gravity * (gravity * horizontalRange * horizontalRange + 2.0F * heightDelta * launchSpeed * launchSpeed);
      float pitch = -(float)Math.toDegrees(Math.atan((launchSpeed * launchSpeed - Math.sqrt(discriminant)) / (gravity * horizontalRange)));
      return new Rotation(yaw, pitch);
   }

   public static double getDistanceToNearestPoint(AABB box) {
      net.minecraft.world.phys.Vec3 eyePos = client.player.getEyePosition();
      net.minecraft.world.phys.Vec3 nearestPoint = null;

      for (double fractionX = 0.0; fractionX <= 1.0; fractionX += 0.05) {
         for (double fractionY = 0.0; fractionY < 1.0; fractionY += 0.05) {
            for (double fractionZ = 0.0; fractionZ <= 1.0; fractionZ += 0.05) {
               net.minecraft.world.phys.Vec3 samplePoint = new net.minecraft.world.phys.Vec3(
                  box.minX + (box.maxX - box.minX) * fractionX, box.minY + (box.maxY - box.minY) * fractionY, box.minZ + (box.maxZ - box.minZ) * fractionZ
               );
               double sampleDistanceSquared = eyePos.distanceToSqr(samplePoint);
               if (nearestPoint == null || eyePos.distanceToSqr(nearestPoint) > sampleDistanceSquared) {
                  nearestPoint = samplePoint;
               }
            }
         }
      }

      return nearestPoint.distanceTo(eyePos);
   }

   public static void setMoveFixMode(MoveFixMode moveFixMode) {
      strafeFixMode = moveFixMode;
   }

   public static Rotation getRotationToBlockFace(Vec3 blockOrigin, Direction face) {
      Vec3 faceTarget = new Vec3(
         blockOrigin.getX() + 0.5 + (double)face.getStepX() * 0.5,
         blockOrigin.getY() + 0.5 + (double)face.getStepY() * 0.5,
         blockOrigin.getZ() + 0.5 + (double)face.getStepZ() * 0.5
      );
      net.minecraft.world.phys.Vec3 pos = client.player.position();
      Double horizontalOffset = 0.0;
      float eyeHeight = 1.62F;
      if (client.player.isSleeping()) {
         eyeHeight = 0.2F;
      }

      if (client.player.isShiftKeyDown()) {
         eyeHeight -= 0.08F;
      }

      Float boxedEyeHeight = eyeHeight;
      net.minecraft.world.phys.Vec3 eyePosition = pos.add(horizontalOffset, boxedEyeHeight.floatValue(), 0.0);
      Vec3 offset = faceTarget.subtract(new Vec3(eyePosition.x, eyePosition.y, eyePosition.z));
      return new Rotation(
         (float)(Mth.atan2(offset.getZ(), offset.getX()) * 180.0F / (float)Math.PI) - 90.0F,
         (float)(-(Mth.atan2(offset.getY(), Math.hypot(offset.getX(), offset.getZ())) * 180.0F / (float)Math.PI))
      );
   }

   public static double getAngleOffsetRadians(float baseYaw, double forward, double sideways) {
      float movementYaw = baseYaw;
      if (forward < 0.0) {
         movementYaw = baseYaw + 180.0F;
      }

      float strafeMultiplier = 1.0F;
      if (forward < 0.0) {
         strafeMultiplier = -0.5F;
      } else if (forward > 0.0) {
         strafeMultiplier = 0.5F;
      }

      if (sideways > 0.0) {
         movementYaw -= 90.0F * strafeMultiplier;
      }

      if (sideways < 0.0) {
         movementYaw += 90.0F * strafeMultiplier;
      }

      return Math.toRadians(movementYaw);
   }

   public static float[] getRotationToEntityCenter(Entity target) {
      double eyeX = client.player.getX();
      double eyeY = client.player.getY() + (double)client.player.getEyeHeight(client.player.getPose());
      double eyeZ = client.player.getZ();
      double targetX = target.getX();
      double targetCenterY = target.getY() + (double)(target.getBbHeight() / 2.0F);
      double targetZ = target.getZ();
      double eyeMinusTargetX = eyeX - targetX;
      double eyeMinusTargetY = eyeY - targetCenterY;
      double eyeMinusTargetZ = eyeZ - targetZ;
      double horizontalDistance = Math.sqrt(Math.pow(eyeMinusTargetX, 2.0) + Math.pow(eyeMinusTargetZ, 2.0));
      double yaw = Math.toDegrees(Math.atan2(eyeMinusTargetZ, eyeMinusTargetX)) + 90.0;
      double polarAngle = Math.toDegrees(Math.atan2(horizontalDistance, eyeMinusTargetY));
      return new float[]{(float)yaw, (float)(90.0 - polarAngle)};
   }

   public static Vec2f getRotationVectorTo(net.minecraft.world.phys.Vec3 origin, net.minecraft.world.phys.Vec3 target) {
      double deltaX = target.x - origin.x;
      double deltaY = target.y - origin.y;
      double deltaZ = target.z - origin.z;
      double horizontalDistance = Math.sqrt(deltaX * deltaX + deltaZ * deltaZ);
      float yaw = (float)Math.toDegrees(Math.atan2(deltaZ, deltaX)) - 90.0F;
      float pitch = (float)(-Math.toDegrees(Math.atan2(deltaY, horizontalDistance)));
      return new Vec2f(Mth.wrapDegrees(yaw), Mth.wrapDegrees(pitch));
   }

   public static void applyPitchToRenderState(AvatarRenderState renderState, float tickDelta) {
      if (rotation != null && lastRotation != null) {
         renderState.xRot = Mth.rotLerp(tickDelta, lastRotation.pitch, rotation.pitch);
      }
   }

   public static net.minecraft.world.phys.Vec3 getRandomPointOnBlockFace(BlockPos position, Direction face) {
      Level world = client.player.level();
      BlockState state = world.getBlockState(position);
      CollisionContext shapeContext = CollisionContext.of(client.player);
      VoxelShape sampleShape = state.getShape(world, position, shapeContext);
      if (sampleShape.isEmpty()) {
         sampleShape = state.getCollisionShape(world, position, shapeContext);
      }

      if (sampleShape.isEmpty()) {
         sampleShape = Shapes.block();
      }

      ArrayList<AABB> shapeBoxes = new ArrayList<>(sampleShape.toAabbs());
      double shapeMinX = Double.POSITIVE_INFINITY;
      double shapeMaxX = Double.NEGATIVE_INFINITY;
      double shapeMinY = Double.POSITIVE_INFINITY;
      double shapeMaxY = Double.NEGATIVE_INFINITY;
      double shapeMinZ = Double.POSITIVE_INFINITY;
      double shapeMaxZ = Double.NEGATIVE_INFINITY;

      for (AABB bounds : shapeBoxes) {
         if (bounds.minX < shapeMinX) {
            shapeMinX = bounds.minX;
         }

         if (bounds.maxX > shapeMaxX) {
            shapeMaxX = bounds.maxX;
         }

         if (bounds.minY < shapeMinY) {
            shapeMinY = bounds.minY;
         }

         if (bounds.maxY > shapeMaxY) {
            shapeMaxY = bounds.maxY;
         }

         if (bounds.minZ < shapeMinZ) {
            shapeMinZ = bounds.minZ;
         }

         if (bounds.maxZ > shapeMaxZ) {
            shapeMaxZ = bounds.maxZ;
         }
      }

      ArrayList<RotationUtils.WeightedBox> faceWeights = new ArrayList<>();

      for (AABB candidateBounds : shapeBoxes) {
         switch (face) {
            case EAST:
               double eastPlaneX = candidateBounds.maxX;
               boolean isEastBoundary = Math.abs(eastPlaneX - shapeMaxX) <= 1.0E-7;

               if (isEastBoundary) {
                  double eastArea = (candidateBounds.maxY - candidateBounds.minY) * (candidateBounds.maxZ - candidateBounds.minZ);
                  if (eastArea > 0.0) {
                     faceWeights.add(new RotationUtils.WeightedBox(candidateBounds, eastArea));
                  }
               }
               break;
            case WEST:
               double westPlaneX = candidateBounds.minX;
               boolean isWestBoundary = Math.abs(westPlaneX - shapeMinX) <= 1.0E-7;

               if (isWestBoundary) {
                  double westArea = (candidateBounds.maxY - candidateBounds.minY) * (candidateBounds.maxZ - candidateBounds.minZ);
                  if (westArea > 0.0) {
                     faceWeights.add(new RotationUtils.WeightedBox(candidateBounds, westArea));
                  }
               }
               break;
            case UP:
               double topPlaneY = candidateBounds.maxY;
               boolean isTopBoundary = Math.abs(topPlaneY - shapeMaxY) <= 1.0E-7;

               if (isTopBoundary) {
                  double topArea = (candidateBounds.maxX - candidateBounds.minX) * (candidateBounds.maxZ - candidateBounds.minZ);
                  if (topArea > 0.0) {
                     faceWeights.add(new RotationUtils.WeightedBox(candidateBounds, topArea));
                  }
               }
               break;
            case DOWN:
               double bottomPlaneY = candidateBounds.minY;
               boolean isBottomBoundary = Math.abs(bottomPlaneY - shapeMinY) <= 1.0E-7;

               if (isBottomBoundary) {
                  double bottomArea = (candidateBounds.maxX - candidateBounds.minX) * (candidateBounds.maxZ - candidateBounds.minZ);
                  if (bottomArea > 0.0) {
                     faceWeights.add(new RotationUtils.WeightedBox(candidateBounds, bottomArea));
                  }
               }
               break;
            case SOUTH:
               double southPlaneZ = candidateBounds.maxZ;
               boolean isSouthBoundary = Math.abs(southPlaneZ - shapeMaxZ) <= 1.0E-7;

               if (isSouthBoundary) {
                  double southArea = (candidateBounds.maxX - candidateBounds.minX) * (candidateBounds.maxY - candidateBounds.minY);
                  if (southArea > 0.0) {
                     faceWeights.add(new RotationUtils.WeightedBox(candidateBounds, southArea));
                  }
               }
               break;
            case NORTH:
               double northPlaneZ = candidateBounds.minZ;
               boolean isNorthBoundary = Math.abs(northPlaneZ - shapeMinZ) <= 1.0E-7;

               if (isNorthBoundary) {
                  double northArea = (candidateBounds.maxX - candidateBounds.minX) * (candidateBounds.maxY - candidateBounds.minY);
                  if (northArea > 0.0) {
                     faceWeights.add(new RotationUtils.WeightedBox(candidateBounds, northArea));
                  }
               }
         }
      }

      if (faceWeights.isEmpty()) {
         for (AABB fallbackBounds : shapeBoxes) {
            double fallbackArea = switch (face.getAxis()) {
               case X -> (fallbackBounds.maxY - fallbackBounds.minY) * (fallbackBounds.maxZ - fallbackBounds.minZ);
               case Y -> (fallbackBounds.maxX - fallbackBounds.minX) * (fallbackBounds.maxZ - fallbackBounds.minZ);
               default -> (fallbackBounds.maxX - fallbackBounds.minX) * (fallbackBounds.maxY - fallbackBounds.minY);
            };
            if (fallbackArea > 0.0) {
               faceWeights.add(new RotationUtils.WeightedBox(fallbackBounds, fallbackArea));
            }
         }
      }

      double totalArea = 0.0;

      for (RotationUtils.WeightedBox weightedFace : faceWeights) {
         totalArea += weightedFace.weight;
      }

      double remainingWeight = random.nextDouble() * totalArea;
      AABB selectedBounds = null;

      for (RotationUtils.WeightedBox candidateFace : faceWeights) {
         remainingWeight -= candidateFace.weight;
         if (remainingWeight <= 0.0) {
            selectedBounds = candidateFace.box;
            break;
         }
      }

      if (selectedBounds == null) {
         selectedBounds = faceWeights.get(faceWeights.size() - 1).box;
      }

      double worldX = (double)position.getX();
      double worldY = (double)position.getY();
      double worldZ = (double)position.getZ();
      switch (face) {
         case EAST:
            double eastY = selectedBounds.minY + random.nextDouble() * (selectedBounds.maxY - selectedBounds.minY);
            double eastZ = selectedBounds.minZ + random.nextDouble() * (selectedBounds.maxZ - selectedBounds.minZ);
            worldX += selectedBounds.maxX;
            worldY += eastY;
            worldZ += eastZ;
            break;
         case WEST:
            double westY = selectedBounds.minY + random.nextDouble() * (selectedBounds.maxY - selectedBounds.minY);
            double westZ = selectedBounds.minZ + random.nextDouble() * (selectedBounds.maxZ - selectedBounds.minZ);
            worldX += selectedBounds.minX;
            worldY += westY;
            worldZ += westZ;
            break;
         case UP:
            double topX = selectedBounds.minX + random.nextDouble() * (selectedBounds.maxX - selectedBounds.minX);
            double topZ = selectedBounds.minZ + random.nextDouble() * (selectedBounds.maxZ - selectedBounds.minZ);
            worldX += topX;
            worldY += selectedBounds.maxY;
            worldZ += topZ;
            break;
         case DOWN:
            double bottomX = selectedBounds.minX + random.nextDouble() * (selectedBounds.maxX - selectedBounds.minX);
            double bottomZ = selectedBounds.minZ + random.nextDouble() * (selectedBounds.maxZ - selectedBounds.minZ);
            worldX += bottomX;
            worldY += selectedBounds.minY;
            worldZ += bottomZ;
            break;
         case SOUTH:
            double southX = selectedBounds.minX + random.nextDouble() * (selectedBounds.maxX - selectedBounds.minX);
            double southY = selectedBounds.minY + random.nextDouble() * (selectedBounds.maxY - selectedBounds.minY);
            worldX += southX;
            worldY += southY;
            worldZ += selectedBounds.maxZ;
            break;
         case NORTH:
            double northX = selectedBounds.minX + random.nextDouble() * (selectedBounds.maxX - selectedBounds.minX);
            double northY = selectedBounds.minY + random.nextDouble() * (selectedBounds.maxY - selectedBounds.minY);
            worldX += northX;
            worldY += northY;
            worldZ += selectedBounds.minZ;
      }

      return new net.minecraft.world.phys.Vec3(worldX, worldY, worldZ);
   }

   public static List<Pair<Rotation, Integer>> getRotationList() {
      return rotationList;
   }

   public static float[] getAimRotation(float targetYaw, float targetPitch, float baseYaw, float basePitch) {
      Minecraft gameClient = Minecraft.getInstance();
      float sensitivity = gameClient.options.sensitivity().get().floatValue();
      float scaledSensitivity = sensitivity * 0.6F + 0.2F;
      float angularStep = scaledSensitivity * scaledSensitivity * scaledSensitivity * 1.2F;
      float yawDelta = targetYaw - baseYaw;
      float pitchDelta = targetPitch - basePitch;
      yawDelta -= yawDelta % angularStep;
      pitchDelta -= pitchDelta % angularStep;
      float quantizedYaw = baseYaw + yawDelta;
      float quantizedPitch = basePitch + pitchDelta;
      if (quantizedPitch > 90.0F) {
         quantizedPitch = 90.0F;
      }

      if (quantizedPitch < -90.0F) {
         quantizedPitch = -90.0F;
      }

      return new float[]{quantizedYaw, quantizedPitch};
   }

   @EventHandler(
      priority = -1145144
   )
   public void onConnectionPacket(ConnectionPacketEvent event) {
      Packet packet = event.packet;
      if (packet instanceof ServerboundMovePlayerPacket playerMoveC2SPacket && playerMoveC2SPacket.hasRot) {
         serverRotation = new Rotation(playerMoveC2SPacket.getYRot(client.player.getYRot()), playerMoveC2SPacket.getXRot(client.player.getXRot()));
      }

      if (packet instanceof ClientboundPlayerPositionPacket playerPositionLookS2CPacket) {
         serverRotation = new Rotation(playerPositionLookS2CPacket.change().yRot(), playerPositionLookS2CPacket.change().xRot());
      }
   }

   public static double clamp(double value, double minimum, double maximum) {
      return Math.max(minimum, Math.min(maximum, value));
   }

   public static void applyBodyYawToRenderState(AvatarRenderState renderState, float tickDelta) {
      if (rotation != null && lastRotation != null) {
         float interpolatedYaw = Mth.rotLerp(tickDelta, lastRotation.yaw, rotation.yaw);
         LocalPlayer playerSnapshot = client.player;
         LivingEntity viewEntity = playerSnapshot;
         float bodyYaw;
         if (viewEntity.getVehicle() instanceof LivingEntity vehicle) {
            float vehicleBodyYaw = Mth.rotLerp(tickDelta, vehicle.yBodyRotO, vehicle.yBodyRot);
            float yawOffset = Mth.clamp(Mth.wrapDegrees(interpolatedYaw - vehicleBodyYaw), -85.0F, 85.0F);
            vehicleBodyYaw = interpolatedYaw - yawOffset;
            if (Math.abs(yawOffset) > 50.0F) {
               vehicleBodyYaw += yawOffset * 0.2F;
            }

            bodyYaw = vehicleBodyYaw;
         } else {
            bodyYaw = Mth.rotLerp(tickDelta, viewEntity.yBodyRotO, viewEntity.yBodyRot);
         }

         Float boxedBodyYaw = bodyYaw;
         renderState.bodyRot = boxedBodyYaw;
         renderState.yRot = Mth.wrapDegrees(interpolatedYaw - renderState.bodyRot);
      }
   }

   @EventHandler
   public void onTick(TickEvent event) {
      if (event.state.equals(Stage.PRE) && rotation != null) {
         Rotation snapshot = rotation;
         lastRotation = new Rotation(snapshot.yaw, snapshot.pitch, snapshot.targetPosition, snapshot.sourcePosition);
      }
   }

   @EventHandler
   public void onJump(JumpEvent event) {
      if (isSilentMoveFixActive() || isStrictMoveFixActive()) {
         event.setYaw(rotation.getYaw());
      }
   }

   public static Rotation getRotationByVector(net.minecraft.world.phys.Vec3 origin, net.minecraft.world.phys.Vec3 target, boolean randomize) {
      net.minecraft.world.phys.Vec3 offset = target.subtract(origin);
      float baseYaw = Mth.wrapDegrees((float)Math.toDegrees(Math.atan2(offset.z, offset.x)) - 90.0F);
      float basePitch = Mth.wrapDegrees((float)(-Math.toDegrees(Math.atan2(offset.y, Math.sqrt(offset.x * offset.x + offset.z * offset.z)))));
      float yawJitter = randomize ? (float)ThreadLocalRandom.current().nextGaussian() * 5.0F : 0.0F;
      float jitteredYaw = baseYaw + yawJitter;
      float pitchJitter = randomize ? (float)ThreadLocalRandom.current().nextGaussian() * 2.0F : 0.0F;
      float jitteredPitch = basePitch + pitchJitter;
      return new Rotation(jitteredYaw, jitteredPitch);
   }

   public static float getMovementYaw() {
      float yaw = client.player.getYRot();
      float forwardSpeed = client.player.zza;
      float sidewaysSpeed = client.player.xxa;
      float baseYaw = yaw;
      float movementYaw = baseYaw;
      if (forwardSpeed < 0.0F) {
         movementYaw = baseYaw + 180.0F;
      }

      float strafeMultiplier = 1.0F;
      if (forwardSpeed < 0.0F) {
         strafeMultiplier = -0.5F;
      } else if (forwardSpeed > 0.0F) {
         strafeMultiplier = 0.5F;
      }

      if (sidewaysSpeed > 0.0F) {
         movementYaw -= 90.0F * strafeMultiplier;
      }

      if (sidewaysSpeed < 0.0F) {
         movementYaw += 90.0F * strafeMultiplier;
      }

      return movementYaw;
   }

   public static net.minecraft.world.phys.Vec3 computeClickPointOnBox(AABB bounds, Direction face, net.minecraft.world.phys.Vec3 rayOrigin, float yaw, double edgeInset) {
      double centerX;
      if (face.getAxis() == Axis.X) {
         if (face == Direction.EAST) {
            centerX = bounds.maxX;
         } else {
            centerX = bounds.minX;
         }
      } else {
         centerX = (bounds.minX + bounds.maxX) * 0.5;
      }

      double centerY;
      if (face.getAxis() == Axis.Y) {
         if (face == Direction.UP) {
            centerY = bounds.maxY;
         } else {
            centerY = bounds.minY;
         }
      } else {
         centerY = (bounds.minY + bounds.maxY) * 0.5;
      }

      double centerZ;
      if (face.getAxis() == Axis.Z) {
         if (face == Direction.SOUTH) {
            centerZ = bounds.maxZ;
         } else {
            centerZ = bounds.minZ;
         }
      } else {
         centerZ = (bounds.minZ + bounds.maxZ) * 0.5;
      }

      net.minecraft.world.phys.Vec3 faceCenter = new net.minecraft.world.phys.Vec3(centerX, centerY, centerZ);
      net.minecraft.world.phys.Vec3 tangentU;
      net.minecraft.world.phys.Vec3 tangentV;
      switch (face.getAxis()) {
         case X:
            tangentU = new net.minecraft.world.phys.Vec3(0.0, 1.0, 0.0);
            tangentV = new net.minecraft.world.phys.Vec3(0.0, 0.0, 1.0);
            break;
         case Y:
            tangentU = new net.minecraft.world.phys.Vec3(1.0, 0.0, 0.0);
            tangentV = new net.minecraft.world.phys.Vec3(0.0, 0.0, 1.0);
            break;
         default:
            tangentU = new net.minecraft.world.phys.Vec3(1.0, 0.0, 0.0);
            tangentV = new net.minecraft.world.phys.Vec3(0.0, 1.0, 0.0);
      }

      double extentU;
      if (tangentU.x != 0.0) {
         extentU = bounds.maxX - bounds.minX;
      } else if (tangentU.y != 0.0) {
         extentU = bounds.maxY - bounds.minY;
      } else {
         extentU = bounds.maxZ - bounds.minZ;
      }

      double halfExtentU = extentU * 0.5;
      double extentV;
      if (tangentV.x != 0.0) {
         extentV = bounds.maxX - bounds.minX;
      } else if (tangentV.y != 0.0) {
         extentV = bounds.maxY - bounds.minY;
      } else {
         extentV = bounds.maxZ - bounds.minZ;
      }

      double halfExtentV = extentV * 0.5;
      double headingRadians = Math.toRadians(yaw + 90.0F);
      net.minecraft.world.phys.Vec3 rayDirection = new net.minecraft.world.phys.Vec3(Math.cos(headingRadians), 0.0, Math.sin(headingRadians));
      net.minecraft.world.phys.Vec3 faceNormal = new net.minecraft.world.phys.Vec3((double)face.getStepX(), (double)face.getStepY(), (double)face.getStepZ());
      double directionDotNormal = faceNormal.dot(rayDirection);
      if (Math.abs(directionDotNormal) > 1.0E-6) {
         double intersectionParameter = faceNormal.dot(faceCenter.subtract(rayOrigin)) / directionDotNormal;
         if (intersectionParameter > 0.0) {
            net.minecraft.world.phys.Vec3 intersectionPoint = rayOrigin.add(rayDirection.scale(intersectionParameter));
            double offsetU = intersectionPoint.subtract(faceCenter).dot(tangentU);
            double offsetV = intersectionPoint.subtract(faceCenter).dot(tangentV);
            if (Math.abs(offsetU) <= halfExtentU && Math.abs(offsetV) <= halfExtentV) {
               net.minecraft.world.phys.Vec3 hitTangentU = tangentU;
               net.minecraft.world.phys.Vec3 hitTangentV = tangentV;
               double insetU = offsetU;
               double insetV = offsetV;
               if (Math.abs(offsetU) >= halfExtentU - 1.0E-4) {
                  insetU = Math.copySign(halfExtentU - edgeInset, offsetU);
               }

               if (Math.abs(offsetV) >= halfExtentV - 1.0E-4) {
                  insetV = Math.copySign(halfExtentV - edgeInset, offsetV);
               }

               return faceCenter.add(hitTangentU.scale(insetU)).add(hitTangentV.scale(insetV));
            }
         }
      }

      net.minecraft.world.phys.Vec3 fallbackTangentU = tangentU;
      net.minecraft.world.phys.Vec3 fallbackTangentV = tangentV;
      net.minecraft.world.phys.Vec3 fallbackEndpoint = rayOrigin.add(rayDirection.scale(100.0));
      double fallbackU = fallbackEndpoint.subtract(faceCenter).dot(fallbackTangentU);
      double fallbackV = fallbackEndpoint.subtract(faceCenter).dot(fallbackTangentV);
      fallbackU = Math.max(-halfExtentU, Math.min(halfExtentU, fallbackU));
      fallbackV = Math.max(-halfExtentV, Math.min(halfExtentV, fallbackV));
      double insetFallbackU = fallbackU;
      double insetFallbackV = fallbackV;
      if (Math.abs(fallbackU) >= halfExtentU - 1.0E-4) {
         insetFallbackU = Math.copySign(halfExtentU - edgeInset, fallbackU);
      }

      if (Math.abs(fallbackV) >= halfExtentV - 1.0E-4) {
         insetFallbackV = Math.copySign(halfExtentV - edgeInset, fallbackV);
      }

      return faceCenter.add(fallbackTangentU.scale(insetFallbackU)).add(fallbackTangentV.scale(insetFallbackV));
   }

   public static Rotation getRandomRotation(List<Pair<Rotation, Integer>> prioritySource) {
      int maximumPriority = prioritySource.stream().mapToInt(Pair::getSecond).max().orElse(-1);
      List<Pair<Rotation, Integer>> highestPriorityCandidates = rotationList.stream().filter(candidate -> hasPriority(maximumPriority, candidate)).toList();
      if (highestPriorityCandidates.size() > 1) {
         Random tieBreaker = new Random();
         return highestPriorityCandidates.get(tieBreaker.nextInt(highestPriorityCandidates.size())).getFirst();
      } else {
         return highestPriorityCandidates.size() == 1 ? highestPriorityCandidates.getFirst().getFirst() : null;
      }
   }

   public static float clampAngleOffset(float offset, float limit) {
      if (Math.abs(offset) < limit) {
         return offset;
      } else if (offset > 0.0F) {
         return limit;
      } else {
         return offset < 0.0F ? -limit : 0.0F;
      }
   }

   public static float getAngleDifferenceToEntity(Entity target) {
      return Math.abs(getRotationToEntityCenter(target)[0] - client.player.getYRot()) % 360.0F > 180.0F ? 360.0F - Math.abs(getRotationToEntityCenter(target)[0] - client.player.getYRot()) % 360.0F : Math.abs(getRotationToEntityCenter(target)[0] - client.player.getYRot()) % 360.0F;
   }

   public static Rotation findVisibleRotationToEntity(Entity observer, Entity target, double maximumDistance) {
      Minecraft gameClient = Minecraft.getInstance();
      if (gameClient.level == null || observer == null || target == null) {
         return null;
      }
      net.minecraft.world.phys.Vec3 originEyePosition = observer.getEyePosition();
      List<net.minecraft.world.phys.Vec3> samplePoints = sampleBoxPoints(target.getBoundingBox());
      Rotation bestRotation = null;
      double nearestDistance = Double.MAX_VALUE;
      for (net.minecraft.world.phys.Vec3 samplePoint : samplePoints) {
         double sampleDistance = originEyePosition.distanceTo(samplePoint);
         if (sampleDistance > maximumDistance) {
            continue;
         }
         Minecraft raycastClient = Minecraft.getInstance();
         BlockHitResult blockHit = raycastClient.level.clip(
            new ClipContext(originEyePosition, samplePoint, Block.COLLIDER, Fluid.NONE, raycastClient.player)
         );
         if (blockHit.getType() != Type.MISS) {
            net.minecraft.world.phys.Vec3 obstruction = blockHit.getLocation();
            double eyeMinusHitX = originEyePosition.x - obstruction.x();
            double eyeMinusHitY = originEyePosition.y - obstruction.y();
            double eyeMinusHitZ = originEyePosition.z - obstruction.z();
            if (!(eyeMinusHitX * eyeMinusHitX + eyeMinusHitY * eyeMinusHitY + eyeMinusHitZ * eyeMinusHitZ
               >= originEyePosition.distanceToSqr(samplePoint) - 0.01)) {
               continue;
            }
         }
         if (sampleDistance < nearestDistance) {
            nearestDistance = sampleDistance;
            double deltaX = samplePoint.x - originEyePosition.x;
            double deltaY = samplePoint.y - originEyePosition.y;
            double deltaZ = samplePoint.z - originEyePosition.z;
            double horizontalDistance = Math.sqrt(deltaX * deltaX + deltaZ * deltaZ);
            float yaw = (float) Math.toDegrees(Math.atan2(deltaZ, deltaX)) - 90.0F;
            float pitch = (float) (-Math.toDegrees(Math.atan2(deltaY, horizontalDistance)));
            bestRotation = new Rotation(yaw, pitch, samplePoint, originEyePosition);
         }
      }
      return bestRotation;
   }

   public static Rotation getRotationToEntityInRange(Entity target, double entityRaycastRange, double directAcceptanceRange, float predictionScale) {
      if (client.player == null) {
         return null;
      } else {
         net.minecraft.world.phys.Vec3 targetEyePosition = target.getEyePosition();
         net.minecraft.world.phys.Vec3 playerEyePosition = client.player.getEyePosition();
         double playerEyeY = client.player.getEyePosition().y;
         double boundsMinY = target.getBoundingBox().minY;
         double boundsMaxY = target.getBoundingBox().maxY;
         double clampedTargetY = playerEyeY < boundsMinY ? boundsMinY : Math.min(playerEyeY, boundsMaxY);
         Rotation aimRotation = getRotationByVector(playerEyePosition, new net.minecraft.world.phys.Vec3(targetEyePosition.x, clampedTargetY, targetEyePosition.z), false);
         Entity cameraEntity = RayCastUtils.client.getCameraEntity();
         EntityHitResult entityHit;
         if (cameraEntity == null) {
            entityHit = null;
         } else {
            net.minecraft.world.phys.Vec3 cameraEyePosition = cameraEntity.getEyePosition();
            float yawCos = Mth.cos(-aimRotation.yaw * (float) (Math.PI / 180.0));
            float yawSin = Mth.sin(-aimRotation.yaw * (float) (Math.PI / 180.0));
            float pitchCos = Mth.cos(aimRotation.pitch * (float) (Math.PI / 180.0));
            float pitchSin = Mth.sin(aimRotation.pitch * (float) (Math.PI / 180.0));
            net.minecraft.world.phys.Vec3 lookDirection = new net.minecraft.world.phys.Vec3((double)(yawSin * pitchCos), (double)(-pitchSin), (double)(yawCos * pitchCos));
            net.minecraft.world.phys.Vec3 rayEnd = cameraEyePosition.add(lookDirection.x * entityRaycastRange, lookDirection.y * entityRaycastRange, lookDirection.z * entityRaycastRange);
            AABB raycastBounds = cameraEntity.getBoundingBox().expandTowards(lookDirection.scale(entityRaycastRange)).inflate(1.0, 1.0, 1.0);
            EntityHitResult computedEntityHit = ProjectileUtil.getEntityHitResult(cameraEntity, cameraEyePosition, rayEnd, raycastBounds, RayCastUtils::isHittable, entityRaycastRange * entityRaycastRange);
            entityHit = computedEntityHit;
         }

         return entityHit != null && entityHit.getType() == Type.ENTITY ? aimRotation : getRotationToEntityInterpolated(target, entityRaycastRange, directAcceptanceRange, predictionScale);
      }
   }

   public static Rotation getRotationBetweenPoints(net.minecraft.world.phys.Vec3 origin, net.minecraft.world.phys.Vec3 target) {
      double deltaX = target.x - origin.x;
      double deltaY = target.y - origin.y;
      double deltaZ = target.z - origin.z;
      double horizontalDistance = Math.sqrt(deltaX * deltaX + deltaZ * deltaZ);
      float yaw = (float)(Math.toDegrees(Math.atan2(deltaZ, deltaX)) - 90.0);
      float pitch = (float)(-Math.toDegrees(Math.atan2(deltaY, horizontalDistance)));
      float wrappedYaw = yaw % 360.0F;
      if (wrappedYaw >= 180.0F) {
         wrappedYaw -= 360.0F;
      }

      if (wrappedYaw < -180.0F) {
         wrappedYaw += 360.0F;
      }

      pitch = Mth.clamp(pitch, -90.0F, 90.0F);
      return new Rotation(wrappedYaw, pitch);
   }

   public RotationUtils() {
      Southside.INSTANCE.getEventBus().subscribe(this);
   }

   @EventHandler
   public void onMotion(MotionEvent event) {
      if (event.getPhase().equals(Stage.PRE) && rotation != null) {
         event.setYaw(rotation.getYaw());
         event.setPitch(rotation.getPitch());
      }
   }

   public static Rotation getRotation() {
      return rotation;
   }

   @EventHandler
   public void onEntityUpdateVelocityInvoke(StrafeEvent event) {
      if (isSilentMoveFixActive() || isStrictMoveFixActive()) {
         event.setYaw(rotation.getYaw());
      }
   }

   public static boolean isEntityHitWithinReach(net.minecraft.world.phys.Vec3 origin, HitResult hitResult, Entity target) {
      if (hitResult.getType() == Type.ENTITY && ((EntityHitResult)hitResult).getEntity() == target) {
         net.minecraft.world.phys.Vec3 hitPosition = hitResult.getLocation();
         AABB targetBounds = target.getBoundingBox();
         boolean originInsideBounds = origin.x > targetBounds.minX && origin.x < targetBounds.maxX && origin.y > targetBounds.minY && origin.y < targetBounds.maxY && origin.z > targetBounds.minZ && origin.z < targetBounds.maxZ;

         return (originInsideBounds || hitPosition.distanceTo(origin) <= 3.0);
      } else {
         return false;
      }
   }

   public static HitResult getCrosshairHitResult(Vec2f rotation) {
      double blockInteractionRange = client.player.blockInteractionRange();
      BlockHitResult blockHit = null;
      Entity cameraEntity = RayCastUtils.client.getCameraEntity();
      if (cameraEntity != null && RayCastUtils.client.level != null) {
         float yaw = rotation.getX();
         float pitch = rotation.getY();
         net.minecraft.world.phys.Vec3 playerEyePosition = new net.minecraft.world.phys.Vec3(RayCastUtils.client.player.getX(), RayCastUtils.client.player.getEyeY(), RayCastUtils.client.player.getZ());
         net.minecraft.world.phys.Vec3 blockLookDirection = RayCastUtils.getRotationVector(pitch, yaw);
         net.minecraft.world.phys.Vec3 blockRayEnd = playerEyePosition.add(blockLookDirection.x * blockInteractionRange, blockLookDirection.y * blockInteractionRange, blockLookDirection.z * blockInteractionRange);
         Block blockShapeType = Block.OUTLINE;
         ClientLevel raycastWorld = RayCastUtils.client.level;
         Fluid fluidMode = Fluid.NONE;
         LocalPlayer raycastPlayer = RayCastUtils.client.player;
         blockHit = raycastWorld.clip(new ClipContext(playerEyePosition, blockRayEnd, blockShapeType, fluidMode, raycastPlayer));
      }

      HitResult selectedHit = blockHit;
      net.minecraft.world.phys.Vec3 cameraPosition = client.player.getEyePosition(1.0F);
      boolean capEntityReach = blockInteractionRange > 3.0;
      double entityDistanceLimitSquared = blockInteractionRange * blockInteractionRange;
      if (blockHit != null) {
         entityDistanceLimitSquared = blockHit.getLocation().distanceToSqr(cameraPosition);
      }

      net.minecraft.world.phys.Vec3 entityLookDirection = getLookVector(rotation.x, rotation.y);
      net.minecraft.world.phys.Vec3 entityRayEnd = cameraPosition.add(entityLookDirection.x * blockInteractionRange, entityLookDirection.y * blockInteractionRange, entityLookDirection.z * blockInteractionRange);
      AABB entitySearchBounds = client.player.getBoundingBox().expandTowards(entityLookDirection.scale(blockInteractionRange)).inflate(1.0);
      EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(client.player, cameraPosition, entityRayEnd, entitySearchBounds, RotationUtils::isValidEntityTarget, entityDistanceLimitSquared);
      if (entityHit != null) {
         net.minecraft.world.phys.Vec3 entityHitPosition = entityHit.getLocation();
         double entityDistanceSquared = cameraPosition.distanceToSqr(entityHitPosition);
         if (capEntityReach && entityDistanceSquared > 9.0) {
            selectedHit = BlockHitResult.miss(entityHitPosition, Direction.getApproximateNearest(entityLookDirection.x, entityLookDirection.y, entityLookDirection.z), BlockPos.containing(entityHitPosition));
         } else if (entityDistanceSquared < entityDistanceLimitSquared || blockHit == null) {
            selectedHit = entityHit;
         }
      }

      return selectedHit;
   }

   public static MoveFixMode getMoveFixMode() {
      return strafeFixMode;
   }


   public static boolean isSilentMoveFixActive() {
      return isMoveFixActiveExcept(MoveFixMode.Strict);
   }

   public static boolean isStrictMoveFixActive() {
      return isMoveFixActiveExcept(MoveFixMode.Silent);
   }

   private static boolean isMoveFixActiveExcept(MoveFixMode excludedMode) {
      return Southside.INSTANCE.getModuleManager().getModuleByClass(StrafeFix.class).isEnabled()
         && getMoveFixMode() != MoveFixMode.Off
         && getMoveFixMode() != excludedMode
         && getRotation() != null;
   }

   public static Rotation getClosestToBlockFace(BlockPos targetBlock, Direction targetFace, float baseYaw, float basePitch) {
      LocalPlayer viewPlayer = Minecraft.getInstance().player;
      if (viewPlayer == null) {
         return new Rotation(baseYaw, 80.5F);
      }

      Rotation initialRotation = new Rotation(baseYaw, basePitch);
      if (ClientRayTraceUtil.didHitBlockFace(
         Minecraft.getInstance().player, initialRotation.yaw, initialRotation.pitch, targetBlock, targetFace, true
      )) {
         return initialRotation;
      }

      BlockState targetState = viewPlayer.level().getBlockState(targetBlock);
      VoxelShape outlineShape = targetState.getShape(viewPlayer.level(), targetBlock);
      if (outlineShape.isEmpty()) {
         outlineShape = Shapes.block();
      }

      List<AABB> shapeBounds = outlineShape.toAabbs();
      Rotation selectedRotation = null;
      Rotation lastClickRotation = null;
      double bestOverallYawDifference = Double.MAX_VALUE;
      net.minecraft.world.phys.Vec3 rayOrigin = ClientRayTraceUtil.eyePos;

      for (AABB localBounds : shapeBounds) {
         AABB worldBounds = localBounds.move(targetBlock);
         net.minecraft.world.phys.Vec3 bestSamplePoint = null;
         ArrayList<net.minecraft.world.phys.Vec3> acceptedPoints = new ArrayList<>();
         List<net.minecraft.world.phys.Vec3> sampledPoints = getAimPointsOnBox(worldBounds, targetFace, rayOrigin, baseYaw);
         double bestBoxYawDifference = Double.MAX_VALUE;

         for (net.minecraft.world.phys.Vec3 samplePoint : sampledPoints) {
            Rotation sampleRotation = getRotationFromOffset(samplePoint.subtract(rayOrigin));
            if (Math.abs(sampleRotation.pitch) > 89.9F) {
               sampleRotation.yaw = baseYaw;
            }

            if (ClientRayTraceUtil.didHitBlockFace(
               Minecraft.getInstance().player, sampleRotation.yaw, sampleRotation.pitch, targetBlock, targetFace, true
            )) {
               double sampleYawDelta = (double)(sampleRotation.yaw - baseYaw);
               double sampleYawDifference = Math.abs(((sampleYawDelta + 180.0) % 360.0 + 360.0) % 360.0 - 180.0);
               if (sampleYawDifference < bestBoxYawDifference) {
                  bestBoxYawDifference = sampleYawDifference;
                  selectedRotation = sampleRotation;
                  bestSamplePoint = samplePoint;
               }
            }
         }

         if (bestSamplePoint != null) {
            acceptedPoints.add(bestSamplePoint);
         }

         net.minecraft.world.phys.Vec3 clickPoint = computeClickPointOnBox(worldBounds, targetFace, rayOrigin, baseYaw, (double)RandomUtils.generateRandomFloat(0.05F, 0.1F));
         lastClickRotation = getRotationFromOffset(clickPoint.subtract(rayOrigin));
         Rotation clickQueryRotation = getRotationFromOffset(clickPoint.subtract(rayOrigin));
         if (ClientRayTraceUtil.didHitBlockFace(
            Minecraft.getInstance().player, clickQueryRotation.yaw, clickQueryRotation.pitch, targetBlock, targetFace, true
         )) {
            acceptedPoints.add(clickPoint);
         }

         for (net.minecraft.world.phys.Vec3 acceptedPoint : acceptedPoints) {
            Rotation acceptedRotation = getRotationFromOffset(acceptedPoint.subtract(rayOrigin));
            if (Math.abs(acceptedRotation.pitch) > 89.9F) {
               acceptedRotation.yaw = baseYaw;
            }

            double acceptedYawDelta = (double)(acceptedRotation.yaw - baseYaw);
            double acceptedYawDifference = Math.abs(((acceptedYawDelta + 180.0) % 360.0 + 360.0) % 360.0 - 180.0);
            if (acceptedYawDifference < bestOverallYawDifference) {
               bestOverallYawDifference = acceptedYawDifference;
               selectedRotation = acceptedRotation;
            }
         }
      }

      return selectedRotation != null ? selectedRotation : lastClickRotation;
   }

   public static void setRotation(Rotation rotation, MoveFixMode moveFixMode) {
      RotationUtils.rotation = rotation;
      strafeFixMode = moveFixMode;
   }

   public static void applyPitchToBlendArgs(Args args) {
      if (rotation != null && lastRotation != null) {
         args.set(1, lastRotation.pitch);
         args.set(2, rotation.pitch);
      }
   }

   public static Rotation getServerRotation() {
      return serverRotation;
   }


   public static Rotation getRotationToPointLeading(net.minecraft.world.phys.Vec3 target, float playerVelocityScale) {
      net.minecraft.world.phys.Vec3 predictedEyePosition = new net.minecraft.world.phys.Vec3(client.player.getX(), client.player.getY() + (double)client.player.getEyeHeight(client.player.getPose()), client.player.getZ())
         .add(client.player.getDeltaMovement().scale((double)playerVelocityScale));
      net.minecraft.world.phys.Vec3 offset = target.subtract(predictedEyePosition);
      double deltaX = offset.x;
      double deltaZ = offset.z;
      double horizontalDistance = Math.sqrt(deltaX * deltaX + deltaZ * deltaZ);
      float yaw = (float)Math.toDegrees(Math.atan2(deltaZ, deltaX)) - 90.0F;
      float pitch = (float)(-Math.toDegrees(Math.atan2(offset.y, horizontalDistance)));
      return new Rotation(yaw, pitch);
   }

   public static Rotation getRotationToFaceCenter(net.minecraft.world.phys.Vec3 blockOrigin, Direction face) {
      double targetX = blockOrigin.x + 0.5;
      double targetY = blockOrigin.y + 0.5;
      double targetZ = blockOrigin.z + 0.5;
      Vec3i vector = face.getUnitVec3i();
      targetX += (double)vector.getX() * 0.5;
      targetY += (double)vector.getY() * 0.5;
      targetZ += (double)vector.getZ() * 0.5;
      net.minecraft.world.phys.Vec3 faceTarget = new net.minecraft.world.phys.Vec3(targetX, targetY, targetZ);
      Minecraft minecraftClient = Minecraft.getInstance();
      LocalPlayer player = minecraftClient.player;
      Rotation result;
      if (player == null) {
         result = new Rotation(0.0F, 0.0F);
      } else {
         net.minecraft.world.phys.Vec3 eyePosition = new net.minecraft.world.phys.Vec3(player.getX(), player.getEyeY(), player.getZ());
         net.minecraft.world.phys.Vec3 offset = faceTarget.subtract(eyePosition);
         double horizontalDistance = Mth.length(offset.x, offset.z);
         float yaw = (float)(Mth.atan2(offset.z, offset.x) * (180.0 / Math.PI)) - 90.0F;
         float pitch = (float)(-(Mth.atan2(offset.y, horizontalDistance) * (180.0 / Math.PI)));
         result = new Rotation(yaw, pitch);
      }

      return result;
   }

   public static double getDistanceToEntity(Entity target) {
      AABB targetBounds = target.getBoundingBox();
      if (target instanceof EndCrystal) {
         net.minecraft.world.phys.Vec3 crystalPosition = target.position();
         targetBounds = new AABB(crystalPosition.x - 1.0, crystalPosition.y, crystalPosition.z - 1.0, crystalPosition.x + 1.0, crystalPosition.y + 2.0, crystalPosition.z + 1.0);
      }

      targetBounds = targetBounds.inflate(0.03);
      double rayRange = 6.0;
      float yaw = getPlayerRotationToPoint(target.position()).yaw;
      float pitch = getPlayerRotationToPoint(target.position()).pitch;
      double negativeYawRadians = Math.toRadians(-yaw);
      double negativePitchRadians = Math.toRadians(-pitch);
      double directionX = Math.cos(negativePitchRadians) * Math.sin(negativeYawRadians);
      double directionY = Math.sin(negativePitchRadians);
      double directionZ = Math.cos(negativePitchRadians) * Math.cos(negativeYawRadians);

      net.minecraft.world.phys.Vec3 lookDirection = new net.minecraft.world.phys.Vec3(directionX, directionY, directionZ);
      double eyeHeight = (double)client.player.getEyeHeight(client.player.getPose());
      net.minecraft.world.phys.Vec3 eyePosition = new net.minecraft.world.phys.Vec3(client.player.getX(), client.player.getY() + eyeHeight, client.player.getZ());
      net.minecraft.world.phys.Vec3 rayEnd = eyePosition.add(lookDirection.scale(rayRange));
      if (targetBounds.contains(eyePosition)) {
         return 0.0;
      }

      Optional<net.minecraft.world.phys.Vec3> boxIntersection = targetBounds.clip(eyePosition, rayEnd);
      if (boxIntersection.isPresent()) {
         double intersectionDistance = eyePosition.distanceTo(boxIntersection.get());
         if (intersectionDistance < Double.MAX_VALUE) {
            return intersectionDistance;
         }
      }
      return Double.MAX_VALUE;
   }

   public static Rotation getRotationToEntityInterpolated(Entity target, double entityRaycastRange, double directAcceptanceRange, float predictionScale) {
      AABB predictedBounds = target.getBoundingBox();
      if (predictionScale != 0.0F) {
         predictedBounds = predictedBounds.move(
            (target.getX() - target.xOld) * (double)predictionScale, (target.getY() - target.yOld) * (double)predictionScale, (target.getZ() - target.zOld) * (double)predictionScale
         );
      }

      net.minecraft.world.phys.Vec3 playerEyePosition = null;
      if (client.player != null) {
         playerEyePosition = client.player.getEyePosition();
      }

      net.minecraft.world.phys.Vec3 nearestPoint = null;
      if (playerEyePosition != null) {
         double clampedX = playerEyePosition.x < predictedBounds.minX
            ? predictedBounds.minX : Math.min(playerEyePosition.x, predictedBounds.maxX);
         double clampedY = playerEyePosition.y < predictedBounds.minY
            ? predictedBounds.minY : Math.min(playerEyePosition.y, predictedBounds.maxY);
         double clampedZ = playerEyePosition.z < predictedBounds.minZ
            ? predictedBounds.minZ : Math.min(playerEyePosition.z, predictedBounds.maxZ);
         nearestPoint = new net.minecraft.world.phys.Vec3(clampedX, clampedY, clampedZ);
      }

      Rotation aimRotation = null;
      if (nearestPoint != null) {
         net.minecraft.world.phys.Vec3 currentEyePosition = client.player.getEyePosition();
         aimRotation = getRotationByVector(currentEyePosition, nearestPoint, false);
      }

      if (nearestPoint != null && nearestPoint.subtract(playerEyePosition).lengthSqr() <= directAcceptanceRange * directAcceptanceRange) {
         return aimRotation;
      } else {
         Rotation raycastRotation = aimRotation;
         Entity cameraEntity = RayCastUtils.client.getCameraEntity();
         EntityHitResult entityHit;
         if (cameraEntity == null) {
            entityHit = null;
         } else {
            net.minecraft.world.phys.Vec3 cameraEyePosition = cameraEntity.getEyePosition();
            float yawCos = Mth.cos(-raycastRotation.yaw * (float) (Math.PI / 180.0));
            float yawSin = Mth.sin(-raycastRotation.yaw * (float) (Math.PI / 180.0));
            float pitchCos = Mth.cos(raycastRotation.pitch * (float) (Math.PI / 180.0));
            float pitchSin = Mth.sin(raycastRotation.pitch * (float) (Math.PI / 180.0));
            net.minecraft.world.phys.Vec3 lookDirection = new net.minecraft.world.phys.Vec3((double)(yawSin * pitchCos), (double)(-pitchSin), (double)(yawCos * pitchCos));
            net.minecraft.world.phys.Vec3 rayEnd = cameraEyePosition.add(lookDirection.x * entityRaycastRange, lookDirection.y * entityRaycastRange, lookDirection.z * entityRaycastRange);
            AABB raycastBounds = cameraEntity.getBoundingBox().expandTowards(lookDirection.scale(entityRaycastRange)).inflate(1.0, 1.0, 1.0);
            EntityHitResult computedEntityHit = ProjectileUtil.getEntityHitResult(cameraEntity, cameraEyePosition, rayEnd, raycastBounds, RayCastUtils::isHittable, entityRaycastRange * entityRaycastRange);
            entityHit = computedEntityHit;
         }

         double maximumAcceptanceRange = Math.max(directAcceptanceRange, entityRaycastRange);
         return entityHit != null && entityHit.getEntity() == target && entityHit.getLocation().subtract(playerEyePosition).lengthSqr() <= maximumAcceptanceRange * maximumAcceptanceRange ? aimRotation : null;
      }
   }

   public static float[] getRotationAnglesToPoint(double targetX, double targetY, double targetZ) {
      double deltaX = targetX - client.player.getX();
      double deltaY = targetY - client.player.getY() - (double)client.player.getEyeHeight(client.player.getPose());
      double deltaZ = targetZ - client.player.getZ();
      double horizontalDistance = Math.sqrt(deltaX * deltaX + deltaZ * deltaZ);
      float yaw = (float)Math.toDegrees(-Math.atan2(deltaX, deltaZ));
      float pitch = (float)Math.toDegrees(-Math.atan2(deltaY, horizontalDistance));
      return new float[]{yaw, pitch};
   }

   public static void applyYawToBlendArgs2(Args args) {
      if (rotation != null && lastRotation != null) {
         args.set(1, lastRotation.yaw);
         args.set(2, rotation.yaw);
      }
   }

   public static List<net.minecraft.world.phys.Vec3> getAimPointsOnBox(AABB bounds, Direction face, net.minecraft.world.phys.Vec3 origin, float yaw) {
      ArrayList<net.minecraft.world.phys.Vec3> points = new ArrayList<>();
      double edgeInset = (double)RandomUtils.generateRandomFloat(0.1F, 0.15F);
      if (face.getAxis() == Axis.Y) {
         double horizontalFaceY = face == Direction.UP ? bounds.maxY : bounds.minY;

         double clampedX = Mth.clamp(origin.x, bounds.minX + edgeInset, bounds.maxX - edgeInset);
         double clampedZ = Mth.clamp(origin.z, bounds.minZ + edgeInset, bounds.maxZ - edgeInset);
         points.add(new net.minecraft.world.phys.Vec3(clampedX, horizontalFaceY, clampedZ));
         double centerX = (bounds.minX + bounds.maxX) * 0.5;
         double centerZ = (bounds.minZ + bounds.maxZ) * 0.5;
         points.add(new net.minecraft.world.phys.Vec3(centerX, horizontalFaceY, centerZ));
      } else {
         double sideCenterX;
         if (face.getAxis() == Axis.X) {
            if (face == Direction.EAST) {
               sideCenterX = bounds.maxX;
            } else {
               sideCenterX = bounds.minX;
            }
         } else {
            sideCenterX = (bounds.minX + bounds.maxX) * 0.5;
         }

         double sideCenterY = (bounds.minY + bounds.maxY) * 0.5;
         double sideCenterZ;
         if (face.getAxis() == Axis.Z) {
            if (face == Direction.SOUTH) {
               sideCenterZ = bounds.maxZ;
            } else {
               sideCenterZ = bounds.minZ;
            }
         } else {
            sideCenterZ = (bounds.minZ + bounds.maxZ) * 0.5;
         }

         points.add(new net.minecraft.world.phys.Vec3(sideCenterX, sideCenterY, sideCenterZ));
         double yawRadians = Math.toRadians(yaw);
         double directionX = -Math.sin(yawRadians);
         double directionZ = Math.cos(yawRadians);
         double columnX = sideCenterX;
         double columnZ = sideCenterZ;
         if (face.getAxis() == Axis.Z) {
            double faceZ = face == Direction.SOUTH ? bounds.maxZ : bounds.minZ;

            if (Math.abs(directionZ) > 1.0E-4) {
               double zPlaneParameter = (faceZ - origin.z) / directionZ;
               if (zPlaneParameter > 0.0) {
                  double projectedX = origin.x + zPlaneParameter * directionX;
                  columnX = Mth.clamp(projectedX, bounds.minX + edgeInset, bounds.maxX - edgeInset);
                  columnZ = faceZ;
               }
            }
         } else if (face.getAxis() == Axis.X) {
            double faceX = face == Direction.EAST ? bounds.maxX : bounds.minX;

            if (Math.abs(directionX) > 1.0E-4) {
               double xPlaneParameter = (faceX - origin.x) / directionX;
               if (xPlaneParameter > 0.0) {
                  double projectedZ = origin.z + xPlaneParameter * directionZ;
                  columnZ = Mth.clamp(projectedZ, bounds.minZ + edgeInset, bounds.maxZ - edgeInset);
                  columnX = faceX;
               }
            }
         }

         for (double sampleY = bounds.minY + 0.1; sampleY < bounds.maxY; sampleY += 0.4) {
            points.add(new net.minecraft.world.phys.Vec3(columnX, sampleY, columnZ));
         }

         points.add(new net.minecraft.world.phys.Vec3(columnX, bounds.maxY - 0.1, columnZ));
         points.add(new net.minecraft.world.phys.Vec3(columnX, bounds.minY + 0.1, columnZ));
      }

      return points;
   }

   public static Rotation getLastRotation() {
      return lastRotation;
   }

   public static net.minecraft.world.phys.Vec3 getLookVector(float yawDegrees, float pitchDegrees) {
      float shiftedYawCos = Mth.cos(-yawDegrees * (float) (Math.PI / 180.0) - (float) Math.PI);
      float shiftedYawSin = Mth.sin(-yawDegrees * (float) (Math.PI / 180.0) - (float) Math.PI);
      float negativePitchCos = -Mth.cos(-pitchDegrees * (float) (Math.PI / 180.0));
      float pitchSin = Mth.sin(-pitchDegrees * (float) (Math.PI / 180.0));
      return new net.minecraft.world.phys.Vec3((double)(shiftedYawSin * negativePitchCos), (double)pitchSin, (double)(shiftedYawCos * negativePitchCos));
   }

   public static net.minecraft.world.phys.Vec3 getBoxFaceCenter(AABB box, Direction face) {
      double x = (box.minX + box.maxX) * 0.5;
      double y = (box.minY + box.maxY) * 0.5;
      double z = (box.minZ + box.maxZ) * 0.5;
      switch (face) {
         case EAST:
            x = box.maxX;
            break;
         case WEST:
            x = box.minX;
            break;
         case UP:
            y = box.maxY;
            break;
         case DOWN:
            y = box.minY;
            break;
         case SOUTH:
            z = box.maxZ;
            break;
         case NORTH:
            z = box.minZ;
      }

      return new net.minecraft.world.phys.Vec3(x, y, z);
   }

   public record WeightedBox(AABB box, double weight) {
   }
}
