package dev.southside.module.impl.misc.hackerdetector.check.impl;

import dev.southside.module.impl.misc.hackerdetector.check.NormalCheck;
import dev.southside.module.impl.misc.hackerdetector.player.PlayerData;

import java.util.LinkedList;
import net.minecraft.world.entity.player.Player;

public class ScaffoldRotationCheck implements NormalCheck {
   private static final double SNAP_THRESHOLD = 35.0;
   private static final double TOTAL_ROTATION_THRESHOLD = 360.0;
   private static final double VARIANCE_THRESHOLD = 70.0;
   private static final double LARGE_DELTA_THRESHOLD = 20.0;
   private static final int YAW_HISTORY_SIZE = 10;
   private static final int SAMPLE_COOLDOWN_TICKS = 40;
   public static boolean enabled = true;

   public boolean hasActiveSample(PlayerData profile) {
      return profile.getTargetBlockPos() != null && !profile.getPlacementTimestamps().isEmpty();
   }

   @Override
   public void onUpdate(PlayerData profile) {
      Player player = profile.getPlayer();
      int age = player.tickCount;
      float yaw = player.getYRot();
      LinkedList<Float> history = profile.getYawHistory();
      history.addLast(yaw);
      if (history.size() > YAW_HISTORY_SIZE) {
         history.removeFirst();
      }
      if (!hasActiveSample(profile) || history.size() < 4) {
         return;
      }
      if (!(age - profile.getLastTowerFlagTick() >= SAMPLE_COOLDOWN_TICKS
         || age - profile.getLastScaffoldSpeedFlagTick() >= SAMPLE_COOLDOWN_TICKS)) {
         return;
      }
      double[] deltas = new double[history.size() - 1];
      for (int index = 0; index < deltas.length; index++) {
         deltas[index] = wrapDegrees((double) (history.get(index + 1) - history.get(index)));
      }

      boolean snapped = false;
      for (int index = Math.max(0, deltas.length - 2); index < deltas.length; index++) {
         if (Math.abs(deltas[index]) > SNAP_THRESHOLD) {
            snapped = true;
            break;
         }
      }
      if (snapped) {
         profile.setRotationSnapCounter(profile.getRotationSnapCounter() + 1);
         if (profile.getRotationSnapCounter() >= 3) {
            profile.flagPlayer(3.0F, "Scaffold (Rotation Snap)");
            profile.setRotationSnapCounter(0);
         }
      } else if (profile.getRotationSnapCounter() > 0) {
         profile.setRotationSnapCounter(profile.getRotationSnapCounter() - 1);
      }

      double totalRotation = 0.0;
      for (double delta : deltas) {
         totalRotation += Math.abs(delta);
      }
      if (totalRotation > TOTAL_ROTATION_THRESHOLD) {
         profile.setRotationSumFlags(profile.getRotationSumFlags() + 1);
         if (profile.getRotationSumFlags() >= 2) {
            profile.flagPlayer(2.0F, "Scaffold (Rotation Sum)");
            profile.setRotationSumFlags(0);
         }
      } else if (profile.getRotationSumFlags() > 0) {
         profile.setRotationSumFlags(profile.getRotationSumFlags() - 1);
      }

      double mean = totalRotation / (double) deltas.length;
      double squaredDeviation = 0.0;
      for (double delta : deltas) {
         double deviation = Math.abs(delta) - mean;
         squaredDeviation += deviation * deviation;
      }
      double variance = squaredDeviation / (double) deltas.length;
      if (variance > VARIANCE_THRESHOLD) {
         profile.setRotationVarianceFlags(profile.getRotationVarianceFlags() + 1);
         if (profile.getRotationVarianceFlags() >= 3) {
            profile.flagPlayer(1.5F, "Scaffold (Rotation Variance)");
            profile.setRotationVarianceFlags(0);
         }
      } else if (profile.getRotationVarianceFlags() > 0) {
         profile.setRotationVarianceFlags(profile.getRotationVarianceFlags() - 1);
      }

      int largeDeltas = 0;
      for (double delta : deltas) {
         if (Math.abs(delta) > LARGE_DELTA_THRESHOLD) {
            largeDeltas++;
         }
      }
      if (largeDeltas > 4) {
         profile.setRotationSwitchCounter(profile.getRotationSwitchCounter() + 1);
         if (profile.getRotationSwitchCounter() >= 2) {
            profile.flagPlayer(1.5F, "Scaffold (Rotation Switch)");
            profile.setRotationSwitchCounter(0);
         }
      } else if (profile.getRotationSwitchCounter() > 0) {
         profile.setRotationSwitchCounter(profile.getRotationSwitchCounter() - 1);
      }
   }

   public static void setCheckEnabled(boolean enabled) {
      ScaffoldRotationCheck.enabled = enabled;
   }

   public static double wrapDegrees(double angle) {
      double wrapped = angle % 360.0;
      if (wrapped > 180.0) {
         wrapped -= 360.0;
      }
      if (wrapped < -180.0) {
         wrapped += 360.0;
      }
      return wrapped;
   }
}
