package dev.southside.utils;

import dev.southside.orbit.EventHandler;
import dev.southside.event.events.SetWorldEvent;
import java.util.ArrayList;
import java.util.List;

public class AttackCounter implements MinecraftInstance {
   public static AttackCounter instance = new AttackCounter();
   public List<Integer> attackTicks = new ArrayList<>();

   public static boolean isExpired(Integer integer) {
      return !(client.player.tickCount >= integer && client.player.tickCount - integer <= 20);
   }

   @EventHandler
   public void onSetWorld(SetWorldEvent setWorldEvent) {
      this.attackTicks.clear();
   }

   public void recordAttack() {
      if (client.player == null) {
         this.attackTicks.clear();
      } else {
         this.attackTicks.add(client.player.tickCount);
      }
   }

   public int getAttackCount() {
      if (client.player == null) {
         this.attackTicks.clear();
      }

      this.attackTicks.removeIf(AttackCounter::isExpired);
      return this.attackTicks.size();
   }
}
