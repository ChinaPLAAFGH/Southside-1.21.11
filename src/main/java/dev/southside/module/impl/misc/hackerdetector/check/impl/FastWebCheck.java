package dev.southside.module.impl.misc.hackerdetector.check.impl;

import dev.southside.module.impl.misc.hackerdetector.check.NormalCheck;
import dev.southside.module.impl.misc.hackerdetector.player.PlayerData;

import dev.southside.utils.MinecraftInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;

public class FastWebCheck implements NormalCheck {
   private static final double MAX_WEB_SPEED = 0.04;
   private static final int FLAG_COOLDOWN_TICKS = 20;

   @Override
   public void onUpdate(PlayerData profile) {
      Player player = profile.getPlayer();
      int age = player.tickCount;
      if (MinecraftInstance.client.level == null || !player.isAlive()) {
         return;
      }
      if (isInCobweb(player)) {
         double velocityX = player.getDeltaMovement().x;
         double velocityZ = player.getDeltaMovement().z;
         double speed = Math.sqrt(velocityX * velocityX + velocityZ * velocityZ);
         if (speed > MAX_WEB_SPEED) {
            profile.setFastWebCounter(profile.getFastWebCounter() + 1);
            if (profile.getFastWebCounter() >= 5) {
               if (age - profile.getLastFastWebFlagTick() > FLAG_COOLDOWN_TICKS) {
                  profile.flagPlayer(Math.min((float) (speed / MAX_WEB_SPEED), 5.0F), "FastWeb");
                  profile.setLastFastWebFlagTick(age);
               }
               profile.setFastWebCounter(0);
            }
         }
      } else if (profile.getFastWebCounter() > 0) {
         profile.setFastWebCounter(profile.getFastWebCounter() - 1);
      }
   }

   public boolean isInCobweb(Player player) {
      BlockPos position = player.blockPosition();
      for (int x = -1; x <= 1; x++) {
         for (int y = -1; y <= 1; y++) {
            for (int z = -1; z <= 1; z++) {
               if (MinecraftInstance.client.level.getBlockState(position.offset(x, y, z)).getBlock() == Blocks.COBWEB) {
                  return true;
               }
            }
         }
      }
      return false;
   }
}
