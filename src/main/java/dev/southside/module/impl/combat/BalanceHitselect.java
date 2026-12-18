package dev.southside.module.impl.combat;

import cc.polyfrost.oneconfig.config.options.impl.Slider;
import cc.polyfrost.oneconfig.config.options.impl.Switch;
import dev.southside.orbit.EventHandler;
import dev.southside.event.Stage;
import dev.southside.event.events.AttackEntityEvent;
import dev.southside.event.events.PacketEvent;
import dev.southside.event.events.TickEvent;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.module.impl.misc.Teams;
import dev.southside.utils.network.PacketUtils;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.Packet;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

public class BalanceHitselect extends Module {
   private static final long MAX_HOLD_TIME_MS = 750L;
   private long holdStartedAt;
   private boolean holdingPackets;
   public Slider startReach = new Slider("Start Reach", 4.0, 0.5, 10.0, 0.01);
   public Slider attackReach = new Slider("Attack Reach", 3.0, 1.0, 6.0, 0.01);
   public Switch fovCheck = new Switch("FOV Check", true);
   public Switch distanceCheck = new Switch("Distance Check", true);
   public Switch debug = new Switch("Debug", true);
   private final List<Packet<?>> queuedPackets = new CopyOnWriteArrayList<>();

   public BalanceHitselect() {
      super(Category.Combat, "Balance Hitselect", "Balance hit select with blink");
   }

   @EventHandler
   public void onAttackEntity(AttackEntityEvent event) {
      if (event.phase == Stage.POST && this.holdingPackets) {
         this.debugMessage("§4[BHS] Release | Attack");
         this.releasePackets();
      }
   }

   @EventHandler
   public void onTick(TickEvent event) {
      if (event.state != Stage.PRE) {
         return;
      }
      if (minecraftClient.player == null || !minecraftClient.player.isAlive() || minecraftClient.player.isDeadOrDying()) {
         this.flushPackets();
         return;
      }
      Player target = findNearestPlayer();
      if (target == null || Teams.isTeammate(target)) {
         if (this.holdingPackets) {
            this.debugMessage("§4[BHS] Release | No Player");
            this.releasePackets();
         }
         return;
      }
      double startDistance = this.startReach.getValue().doubleValue();
      double attackDistance = this.attackReach.getValue().doubleValue();
      double distance = minecraftClient.player.distanceTo(target);
      boolean inFov = !this.fovCheck.getValue() || this.isWithinFov(target, 180.0);
      boolean shouldHold = distance < startDistance && inFov;
      if (this.distanceCheck.getValue()) {
         shouldHold = shouldHold && distance >= attackDistance;
      }
      if (shouldHold) {
         if (!this.holdingPackets) {
            this.debugMessage("§2[BHS] Cache | Distance: %s", distance);
            this.holdingPackets = true;
            this.holdStartedAt = System.currentTimeMillis();
         }
      } else if (this.holdingPackets) {
         String reason = "Condition not met";
         if (this.distanceCheck.getValue() && distance < attackDistance) {
            reason = "Too Close";
         } else if (distance >= startDistance) {
            reason = "Too Far";
         } else if (this.fovCheck.getValue() && !this.isWithinFov(target, 180.0)) {
            reason = "Out of FOV";
         }
         this.debugMessage("§4[BHS] Release | %s | Distance: %s", reason, distance);
         this.releasePackets();
      }
      if (this.holdingPackets && System.currentTimeMillis() - this.holdStartedAt >= MAX_HOLD_TIME_MS) {
         this.debugMessage("§4[BHS] Release | Timeout");
         this.releasePackets();
      }
   }

   @EventHandler
   public void onPacket(PacketEvent event) {
      if (event.isSend() && this.holdingPackets) {
         this.queuedPackets.add(event.packet);
         event.setCancelled(true);
      }
   }

   private void releasePackets() {
      this.flushPackets();
      this.holdingPackets = false;
   }

   private void flushPackets() {
      for (Packet<?> packet : this.queuedPackets) {
         PacketUtils.sendPacketNoEvent(packet);
      }
      this.queuedPackets.clear();
   }

   private void debugMessage(String format, Object... arguments) {
      if (minecraftClient.level != null && minecraftClient.player != null && this.debug.getValue()) {
         this.sendChatPrefix(String.format(format, arguments));
      }
   }

   public boolean isWithinFov(Player target, double fieldOfView) {
      if (minecraftClient.player == null || target == null) {
         return false;
      }
      double deltaX = target.getX() - minecraftClient.player.getX();
      double deltaZ = target.getZ() - minecraftClient.player.getZ();
      double yawDifference = Math.toDegrees(Math.atan2(deltaZ, deltaX)) - minecraftClient.player.getYRot() - 90.0;
      yawDifference = Mth.wrapDegrees(yawDifference);
      return Math.abs(yawDifference) <= fieldOfView / 2.0;
   }

   public static Player findNearestPlayer() {
      Player nearest = null;
      double nearestDistance = Double.MAX_VALUE;
      Minecraft client = Minecraft.getInstance();
      if (client.level != null) {
         for (Player candidate : client.level.players()) {
            if (candidate != client.player) {
               double distance = client.player == null ? 0.0 : (double)client.player.distanceTo(candidate);
               if (distance < nearestDistance) {
                  nearestDistance = distance;
                  nearest = candidate;
               }
            }
         }
      }
      return nearest;
   }
}
