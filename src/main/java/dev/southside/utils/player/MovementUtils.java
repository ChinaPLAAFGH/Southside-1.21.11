package dev.southside.utils.player;

import dev.southside.event.Stage;
import dev.southside.event.events.EntityMoveEvent;
import dev.southside.event.events.PlayerTickEvent;
import dev.southside.event.events.SetWorldEvent;
import dev.southside.event.events.TickEvent;
import dev.southside.orbit.EventHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundExplodePacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.world.phys.Vec3;

public final class MovementUtils {
   public static final MovementUtils INSTANCE = new MovementUtils();
   public static int velocityHoldTicks = 0;
   public static boolean cancelMove = false;
   public static Vec3 savedVelocity;
   public static double savedFallDistance = 0.0F;
   public static int holdTicks = 0;
   public static Minecraft mc = Minecraft.getInstance();
   public static boolean externalOverride;
   private static boolean awaitingPositionTick;

   private static boolean isWorldUnavailable() {
      return Minecraft.getInstance() == null
         || Minecraft.getInstance().player == null
         || Minecraft.getInstance().level == null;
   }

   public static void cancelMove() {
      if (mc.player == null || mc.level == null || cancelMove || externalOverride) {
         return;
      }
      savedVelocity = mc.player.getDeltaMovement();
      savedFallDistance = mc.player.fallDistance;
      cancelMove = true;
   }

   public static void onServerPositionApplied() {
      // The resolved server movement supersedes the pre-teleport snapshot.
      // Do not call resetMove(): that would overwrite the new velocity again.
      clearHeldMovement();
      awaitingPositionTick = true;
      externalOverride = true;
   }

   @EventHandler
   public void onSetWorld(SetWorldEvent event) {
      clearHeldMovement();
      awaitingPositionTick = false;
      externalOverride = false;
   }

   private static void clearHeldMovement() {
      cancelMove = false;
      savedVelocity = null;
      savedFallDistance = 0.0;
      holdTicks = 0;
      velocityHoldTicks = 0;
   }

   public static void resetMove() {
      if (isWorldUnavailable() || mc.player.getDeltaMovement() == null || savedVelocity == null) {
         return;
      }
      cancelMove = false;
      velocityHoldTicks = 0;
      mc.player.setDeltaMovement(savedVelocity);
      savedVelocity = null;
      mc.player.fallDistance = savedFallDistance;
   }

   @EventHandler
   public void onPlayerTick(PlayerTickEvent event) {
      if (isWorldUnavailable() || mc.player.getDeltaMovement() == null) {
         return;
      }
      if (awaitingPositionTick) {
         // Keep externalOverride for this whole tick so vanilla can resolve the
         // teleport's velocity and ground collision before a module freezes again.
         awaitingPositionTick = false;
         return;
      }
      if (holdTicks > 0) {
         holdTicks--;
         if (!isWorldUnavailable() && mc.player.getDeltaMovement() != null
            && !externalOverride && mc.player != null && !cancelMove) {
            cancelMove = true;
            savedVelocity = mc.player.getDeltaMovement();
            savedFallDistance = mc.player.fallDistance;
         }
      }
      if (cancelMove) {
         restoreSavedMovement();
      }
   }

   @EventHandler
   public void onClientTick(TickEvent event) {
      if (isWorldUnavailable() || mc.player.getDeltaMovement() == null) {
         return;
      }
      if (event.getState() == Stage.PRE) {
         externalOverride = awaitingPositionTick;
         resetMove();
      } else if (cancelMove) {
         restoreSavedMovement();
      }
   }

   @EventHandler
   public void onEntityMove(EntityMoveEvent event) {
      if (!isWorldUnavailable() && mc.player.getDeltaMovement() != null && cancelMove) {
         event.setCancelled(true);
      }
   }

   private static void restoreSavedMovement() {
      mc.player.setDeltaMovement(savedVelocity);
      mc.player.fallDistance = savedFallDistance;
   }

   public static void onPacketReceived(Packet<?> packet) {
      if (isWorldUnavailable() || mc.player.getDeltaMovement() == null) {
         return;
      }
      if (packet instanceof ClientboundSetEntityMotionPacket velocity && cancelMove && mc.player.getId() == velocity.getId()) {
         savedVelocity = new Vec3(
            velocity.getMovement().x,
            velocity.getMovement().y,
            velocity.getMovement().z
         );
      }
      if (packet instanceof ClientboundExplodePacket explosion && cancelMove) {
         explosion.playerKnockback().ifPresent(MovementUtils::onExplosionKnockback);
      }
   }

   public static void setVelocityHoldTicks(int ticks) {
      if (!isWorldUnavailable()) {
         holdTicks = ticks;
      }
   }

   public static void onExplosionKnockback(Vec3 knockback) {
      // The recovered baseline discards the new vector returned by add.
      savedVelocity.add(knockback.x, knockback.y, knockback.z);
   }
}
