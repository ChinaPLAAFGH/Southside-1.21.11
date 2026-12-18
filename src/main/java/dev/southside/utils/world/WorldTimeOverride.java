package dev.southside.utils.world;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;

public final class WorldTimeOverride {
   private ClientLevel world;
   private long serverTimeOfDay;
   private boolean serverTicksTimeOfDay;
   private long fastTime;
   private long lastFastTickMillis;
   private boolean fastMode;
   private boolean active;

   public void capture(ClientLevel world) {
      this.world = world;
      active = false;
      fastMode = false;
      lastFastTickMillis = System.currentTimeMillis();
      if (world != null) {
         serverTimeOfDay = world.getDayTime();
         serverTicksTimeOfDay = world.tickDayTime;
         fastTime = serverTimeOfDay;
      }
   }

   private void bind(ClientLevel world) {
      if (this.world != world) {
         capture(world);
      }
   }

   public void applyPinned(ClientLevel world, long timeOfDay) {
      bind(world);
      if (world == null) {
         return;
      }
      if (!active) {
         capture(world);
      }
      active = true;
      fastMode = false;
      world.setTimeFromServer(world.getGameTime(), timeOfDay, false);
   }

   public void applyFast(ClientLevel world, double speed) {
      bind(world);
      if (world == null) {
         return;
      }
      if (!active) {
         capture(world);
      }
      long now = System.currentTimeMillis();
      if (!fastMode) {
         fastTime = world.getDayTime();
         lastFastTickMillis = now;
         fastMode = true;
      }
      long elapsed = Math.max(0L, now - lastFastTickMillis);
      lastFastTickMillis = now;
      fastTime += (long)(elapsed / 50.0 * speed * 20.0);
      active = true;
      world.setTimeFromServer(world.getGameTime(), fastTime, false);
   }

   public void acceptServerTime(ClientLevel world, ClientboundSetTimePacket packet) {
      bind(world);
      if (world == null) {
         return;
      }
      serverTimeOfDay = packet.dayTime();
      serverTicksTimeOfDay = packet.tickDayTime();
      world.setTimeFromServer(packet.gameTime(), active ? world.getDayTime() : serverTimeOfDay,
         !active && serverTicksTimeOfDay);
   }

   public void restore(ClientLevel currentWorld) {
      if (active && world != null && world == currentWorld) {
         world.setTimeFromServer(world.getGameTime(), serverTimeOfDay, serverTicksTimeOfDay);
      }
      active = false;
      fastMode = false;
      world = null;
   }
}
