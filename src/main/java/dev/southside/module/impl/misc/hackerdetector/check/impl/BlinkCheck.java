package dev.southside.module.impl.misc.hackerdetector.check.impl;

import dev.southside.module.impl.misc.hackerdetector.check.NormalCheck;
import dev.southside.module.impl.misc.hackerdetector.player.PlayerData;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

public class BlinkCheck implements NormalCheck {
   private static final double STILL_DISTANCE = 0.01;
   private static final int BLINK_THRESHOLD = 5;
   private static final double TELEPORT_DISTANCE = 1.5;
   private static final int FLAG_COOLDOWN_TICKS = 30;

   @Override
   public void onUpdate(PlayerData profile) {
      Player player = profile.getPlayer();
      int age = player.tickCount;
      Vec3 position = player.position();
      Vec3 previous = profile.getLastPosition();
      if (previous == null) {
         profile.setLastPosition(position);
         return;
      }
      double deltaX = position.x - previous.x;
      double deltaZ = position.z - previous.z;
      double distance = Math.sqrt(deltaX * deltaX + deltaZ * deltaZ);
      if (distance < STILL_DISTANCE && player.isAlive() && !player.isPassenger()) {
         profile.setBlinkCounter(profile.getBlinkCounter() + 1);
      } else if (profile.getBlinkCounter() >= BLINK_THRESHOLD) {
         if (distance > TELEPORT_DISTANCE && age - profile.getLastBlinkTick() > FLAG_COOLDOWN_TICKS) {
            float stillWeight = Math.min((float) profile.getBlinkCounter() / 10.0F, 3.0F);
            float distanceWeight = Math.min((float) (distance / TELEPORT_DISTANCE), 3.0F);
            profile.flagPlayer(1.0F + stillWeight + distanceWeight, "Blink");
            profile.setLastBlinkTick(age);
            profile.setStutterCounter(0);
         }
         profile.setBlinkCounter(0);
      } else {
         if (profile.getBlinkCounter() >= 2 && distance > 0.5) {
            profile.setStutterCounter(profile.getStutterCounter() + 1);
            if (profile.getStutterCounter() >= 4 && age - profile.getLastBlinkTick() > FLAG_COOLDOWN_TICKS) {
               profile.flagPlayer(2.0F, "Blink (Stutter)");
               profile.setLastBlinkTick(age);
               profile.setStutterCounter(0);
            }
         } else if (distance > STILL_DISTANCE && profile.getStutterCounter() > 0) {
            profile.setStutterCounter(profile.getStutterCounter() - 1);
         }
         profile.setBlinkCounter(0);
      }
      profile.setLastPosition(position);
   }
}
