package dev.southside.module.impl.misc.hackerdetector.check.impl;

import dev.southside.module.impl.misc.hackerdetector.check.NormalCheck;
import dev.southside.module.impl.misc.hackerdetector.player.PlayerData;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

public class ScaffoldTowerCheck implements NormalCheck {
   private static final int TOWER_COOLDOWN_TICKS = 50;
   private static final int FLAG_COOLDOWN_TICKS = 40;
   private static final int DECAY_INTERVAL_TICKS = 18;
   private static final double MOVE_SPEED_THRESHOLD = 0.05;
   private static final double JUMP_VELOCITY_THRESHOLD = 0.2;

   @Override
   public void onUpdate(PlayerData profile) {
      Player player = profile.getPlayer();
      int age = player.tickCount;
      if (profile.getTargetBlockPos() == null || profile.getPlacementTimestamps().isEmpty()) {
         return;
      }
      if (profile.getLastTargetBlockY() != -1 && profile.getTargetBlockPos().getY() > profile.getLastTargetBlockY()) {
         profile.setLastTowerRiseTick(age);
      }
      Vec3 velocity = player.getDeltaMovement();
      double speed = Math.sqrt(velocity.x * velocity.x + velocity.z * velocity.z);
      boolean moving = speed > MOVE_SPEED_THRESHOLD;
      boolean jumping = !player.onGround() && velocity.y > JUMP_VELOCITY_THRESHOLD;
      boolean towerCooldownExpired = age - profile.getLastTowerRiseTick() > TOWER_COOLDOWN_TICKS;
      if (moving && jumping && towerCooldownExpired) {
         int jumps = profile.getTowerJumpCount() + 1;
         profile.setTowerJumpCount(jumps);
         if (jumps >= 3 && age - profile.getLastTowerFlagTick() > FLAG_COOLDOWN_TICKS) {
            profile.flagPlayer(4.0F, "Scaffold (Jumping)");
            profile.setLastTowerFlagTick(age);
            profile.setTowerJumpCount(0);
         }
      } else {
         int decayTicks = profile.getTowerDecayTicks() + 1;
         profile.setTowerDecayTicks(decayTicks);
         if (decayTicks >= DECAY_INTERVAL_TICKS) {
            if (profile.getTowerJumpCount() > 0) {
               profile.setTowerJumpCount(profile.getTowerJumpCount() - 1);
            }
            profile.setTowerDecayTicks(0);
         }
      }
   }
}
