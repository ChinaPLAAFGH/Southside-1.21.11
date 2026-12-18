package dev.southside.utils.player;

import dev.southside.utils.types.Rotation;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

public class SmoothRotationUtil {
   public static final Minecraft minecraftClient = Minecraft.getInstance();
   public static final float step = 0.15F;
   public static final float tolerance = 0.1F;
   public static Rotation targetRotation = null;
   public static Rotation startRotation = null;
   public static boolean active = false;

   public static Rotation rotationToFaceKeepingYaw(BlockPos position, Direction face) {
      if (minecraftClient.player == null) {
         return null;
      } else {
         Vec3 faceTarget = Vec3.atCenterOf(position).add((double)face.getStepX() * 0.5, (double)face.getStepY() * 0.5, (double)face.getStepZ() * 0.5);
         Vec3 eyePos = minecraftClient.player.getEyePosition();
         Vec3 offset = faceTarget.subtract(eyePos);
         float yaw = minecraftClient.player.getYRot();
         double yawRadians = Math.toRadians(yaw);
         double forwardDistance = offset.x * -Math.sin(yawRadians) + offset.z * Math.cos(yawRadians);
         float pitch = (float)Math.toDegrees(-Math.atan2(offset.y, Math.abs(forwardDistance)));
         return new Rotation(yaw, pitch);
      }
   }

   public static void reset() {
      active = false;
      targetRotation = null;
   }

   public static Rotation interpolateToFaceCenter(BlockPos position, Direction face, Rotation from, float amount) {
      if (minecraftClient.player == null) {
         return null;
      } else {
         Rotation to = rotationToFaceCenter(position, face);
         return to == null ? null : interpolate(from, to, amount);
      }
   }

   public static float wrapDegrees(float angleDegrees) {
      float wrapped = angleDegrees % 360.0F;
      if (wrapped >= 180.0F) {
         wrapped -= 360.0F;
      }

      if (wrapped < -180.0F) {
         wrapped += 360.0F;
      }

      return wrapped;
   }

   public static Rotation clampTowardFace(BlockPos position, Direction face, float maxYawChange, float maxPitchChange) {
      if (minecraftClient.player == null) {
         return null;
      } else {
         Rotation target = rotationToFaceCenter(position, face);
         if (target == null) {
            return null;
         } else {
            Rotation current = new Rotation(minecraftClient.player.getYRot(), minecraftClient.player.getXRot());
            float yawDelta = wrapDegrees(target.getYaw() - current.getYaw());
            float pitchDelta = target.getPitch() - current.getPitch();
            yawDelta = Mth.clamp(yawDelta, -maxYawChange, maxYawChange);
            pitchDelta = Mth.clamp(pitchDelta, -maxPitchChange, maxPitchChange);
            float newYaw = current.getYaw() + yawDelta;
            float newPitch = Mth.clamp(current.getPitch() + pitchDelta, -90.0F, 90.0F);
            return new Rotation(newYaw, newPitch);
         }
      }
   }

   public static void beginSmooth(BlockPos position, Direction face) {
      if (minecraftClient.player != null) {
         targetRotation = rotationToFaceCenter(position, face);
         startRotation = new Rotation(minecraftClient.player.getYRot(), minecraftClient.player.getXRot());
         active = true;
      }
   }

   public static Rotation smoothToFaceStep(BlockPos position, Direction face, Rotation from) {
      if (minecraftClient.player == null) {
         return null;
      } else {
         Rotation to = rotationToFaceCenter(position, face);
         return to == null ? null : interpolate(from, to, 0.15F);
      }
   }

   public static Rotation nextSmoothRotation(Rotation current) {
      if (active && minecraftClient.player != null && targetRotation != null) {
         startRotation = current;
         Rotation interpolated = interpolate(startRotation, targetRotation, 0.15F);
         Rotation targetSnapshot = targetRotation;
         float targetPitchSnapshot = targetSnapshot.pitch;
         float interpolatedYaw = interpolated.yaw;
         if ((float)Math.hypot((double)(((interpolatedYaw - targetPitchSnapshot) % 360.0F + 540.0F) % 360.0F - 180.0F), (double)(interpolated.pitch - targetSnapshot.pitch)) < 0.1F) {
            active = false;
            Rotation completedTarget = targetRotation;
            return new Rotation(completedTarget.yaw, completedTarget.pitch, completedTarget.targetPosition, completedTarget.sourcePosition);
         } else {
            return interpolated;
         }
      } else {
         return null;
      }
   }

   public static boolean isSmoothActive() {
      return active;
   }

   public static Rotation smoothToFaceOffset(BlockPos position, Direction face, Rotation from, float amount) {
      if (minecraftClient.player == null) {
         return null;
      } else {
         Rotation to = rotationToFaceKeepingYaw(position, face);
         return to == null ? null : interpolate(from, to, amount);
      }
   }

   public static Rotation interpolateToFaceMidpoint(BlockPos position, Direction face, Rotation from, float amount) {
      if (minecraftClient.player == null) {
         return null;
      } else {
         Rotation to = rotationToFaceMidpoint(position, face);
         return to == null ? null : interpolate(from, to, amount);
      }
   }

   public static Rotation rotationToFaceMidpoint(BlockPos position, Direction face) {
      if (minecraftClient.player == null) {
         return null;
      } else {
         Vec3 faceTarget = Vec3.atCenterOf(position).add((double)face.getStepX() * 0.501, (double)face.getStepY() * 0.301, (double)face.getStepZ() * 0.501);
         Vec3 eyePos = minecraftClient.player.getEyePosition();
         double deltaX = faceTarget.x - eyePos.x;
         double deltaY = faceTarget.y - eyePos.y;
         double deltaZ = faceTarget.z - eyePos.z;
         double horizontalDistance = Math.sqrt(deltaX * deltaX + deltaZ * deltaZ);
         float yaw = (float)Math.toDegrees(Math.atan2(deltaZ, deltaX)) - 90.0F;
         float pitch = (float)(-Math.toDegrees(Math.atan2(deltaY, horizontalDistance)));
         return new Rotation(yaw, pitch, faceTarget, eyePos);
      }
   }

   public static Rotation interpolate(Rotation from, Rotation to, float amount) {
      float yawDelta = wrapDegrees(to.getYaw() - from.getYaw());
      float pitchDelta = to.getPitch() - from.getPitch();
      if (Math.abs(yawDelta) < 0.1F && Math.abs(pitchDelta) < 0.1F) {
         return new Rotation(to.yaw, to.pitch, to.targetPosition, to.sourcePosition);
      } else {
         float newYaw = from.getYaw() + yawDelta * amount;
         float newPitch = from.getPitch() + pitchDelta * amount;
         newPitch = Mth.clamp(newPitch, -90.0F, 90.0F);
         return new Rotation(newYaw, newPitch);
      }
   }

   public static Rotation rotationToFaceCenter(BlockPos position, Direction face) {
      if (minecraftClient.player == null) {
         return null;
      } else {
         Vec3 faceTarget = Vec3.atCenterOf(position).add((double)face.getStepX() * 0.501, (double)face.getStepY() * 0.501, (double)face.getStepZ() * 0.501);
         Vec3 eyePos = minecraftClient.player.getEyePosition();
         double deltaX = faceTarget.x - eyePos.x;
         double deltaY = faceTarget.y - eyePos.y;
         double deltaZ = faceTarget.z - eyePos.z;
         double horizontalDistance = Math.sqrt(deltaX * deltaX + deltaZ * deltaZ);
         float yaw = (float)Math.toDegrees(Math.atan2(deltaZ, deltaX)) - 90.0F;
         float pitch = (float)(-Math.toDegrees(Math.atan2(deltaY, horizontalDistance)));
         return new Rotation(yaw, pitch, faceTarget, eyePos);
      }
   }
}
