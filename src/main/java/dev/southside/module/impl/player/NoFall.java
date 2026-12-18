package dev.southside.module.impl.player;

import cc.polyfrost.oneconfig.config.options.impl.Slider;
import dev.southside.event.events.PacketEvent;
import dev.southside.event.events.PlayerTickEvent;
import dev.southside.event.events.SetWorldEvent;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.orbit.EventHandler;
import dev.southside.utils.network.PacketUtils;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;

public class NoFall extends Module {
   private static final double TELEPORT_Y_OFFSET = 1.0E-8;
   private static final int NETWORK_TIMEOUT_TICKS = 40;
   private static final int POSITION_PACKET_INTERVAL_TICKS = 20;

   private enum State {
      IDLE, WAIT_CONTACT, WAIT_CORRECTION, WAIT_CONFIRM, REPLACE_POSITION
   }

   public final Slider fallDistance = new Slider("Fall Distance", 3.0F, 1.0F, 15.0F, 1.0F);

   private LocalPlayer trackedPlayer;
   private volatile State state = State.IDLE;
   private int stateTicks;
   private int correctionId;
   private boolean forcePositionUpdate;

   public NoFall() {
      super(Category.Player, "NoFall", "NoFallNoFallNoFallNoFallNoFallNoFall");
   }

   @Override
   public void onEnable() {
      resetTracking();
      super.onEnable();
   }

   @Override
   public void onDisable() {
      if (mc.player != null && mc.player == trackedPlayer && (isAwaitingCorrection() || forcePositionUpdate)) {
         mc.player.positionReminder = POSITION_PACKET_INTERVAL_TICKS;
      }
      resetTracking();
      super.onDisable();
   }

   public boolean isAwaitingCorrection() {
      State current = state;
      return current == State.WAIT_CORRECTION || current == State.WAIT_CONFIRM || current == State.REPLACE_POSITION;
   }

   @EventHandler
   public void onSetWorld(SetWorldEvent event) {
      resetTracking();
   }

   @EventHandler
   public void onPlayerTick(PlayerTickEvent event) {
      LocalPlayer player = mc.player;
      if (player == null || mc.level == null || !player.isAlive()) {
         resetTracking();
         return;
      }
      if (player != trackedPlayer) {
         resetTracking();
         trackedPlayer = player;
      }
      if (forcePositionUpdate) {
         player.positionReminder = POSITION_PACKET_INTERVAL_TICKS;
         forcePositionUpdate = false;
      }

      if (isAwaitingCorrection()) {
         if (++stateTicks > NETWORK_TIMEOUT_TICKS) {
            player.positionReminder = POSITION_PACKET_INTERVAL_TICKS;
            finishCycle();
         }
         return;
      }
      if (!isFalling(player) || !wouldTakeFallDamage(player)) {
         if (state == State.WAIT_CONTACT) {
            finishCycle();
         }
         return;
      }
      if (state == State.IDLE) {
         state = State.WAIT_CONTACT;
      }
   }

   @EventHandler(priority = -200)
   public void onPacket(PacketEvent event) {
      if (event.isCancelled()) {
         return;
      }
      if (!event.isSend()) {
         if (event.getPacket() instanceof ClientboundPlayerPositionPacket correction) {
            LocalPlayer player = mc.player;
            // Receive events may run on Netty; queue this before vanilla applies the correction.
            mc.execute(() -> {
               if (isEnabled() && player != null && player == mc.player && player == trackedPlayer
                  && mc.getConnection() != null
                  && mc.getConnection().getConnection() == event.getConnection()
                  && isAwaitingCorrection()) {
                  correctionId = correction.id();
                  stateTicks = 0;
                  state = State.WAIT_CONFIRM;
               }
            });
         }
         return;
      }

      LocalPlayer player = mc.player;
      if (player == null || player != trackedPlayer || mc.level == null || mc.getConnection() == null
         || mc.getConnection().getConnection() != event.getConnection() || !event.getConnection().isConnected()) {
         resetTracking();
         return;
      }

      if (event.getPacket() instanceof ServerboundMovePlayerPacket movement) {
         if (state == State.WAIT_CONTACT && movement.isOnGround()) {
            beginCorrection(event, player);
         } else if (state == State.REPLACE_POSITION && movement instanceof ServerboundMovePlayerPacket.PosRot) {
            replaceCorrectionPosition(event, movement, player);
         } else if (isAwaitingCorrection()) {
            event.setCancelled(true);
         }
      } else if (state == State.WAIT_CONFIRM
         && event.getPacket() instanceof ServerboundAcceptTeleportationPacket confirmation
         && confirmation.getId() == correctionId) {
         // 1.21.4 sends the teleport ID first, followed by a separate full-position packet.
         try {
            PacketUtils.sendPacketNoEvent(confirmation);
            event.setCancelled(true);
            stateTicks = 0;
            state = State.REPLACE_POSITION;
         } catch (RuntimeException exception) {
            finishCycle();
            throw exception;
         }
      }
   }

   private void beginCorrection(PacketEvent event, LocalPlayer player) {
      if (LivingEntity.canGlideUsing(player.getItemBySlot(EquipmentSlot.CHEST), EquipmentSlot.CHEST)) {
         finishCycle();
         return;
      }

      state = State.WAIT_CORRECTION;
      stateTicks = 0;
      try {
         PacketUtils.sendPacketNoEvent(new ServerboundPlayerCommandPacket(player, ServerboundPlayerCommandPacket.Action.START_FALL_FLYING));
         // Do not send the first ground contact before the correction is processed.
         event.setCancelled(true);
      } catch (RuntimeException exception) {
         finishCycle();
         throw exception;
      }
   }

   private void replaceCorrectionPosition(PacketEvent event, ServerboundMovePlayerPacket movement, LocalPlayer player) {
      double x = movement.getX(player.getX());
      double y = movement.getY(player.getY()) + TELEPORT_Y_OFFSET;
      double z = movement.getZ(player.getZ());
      ServerboundMovePlayerPacket.PosRot replacement = new ServerboundMovePlayerPacket.PosRot(
         x, y, z, movement.getYRot(player.getYRot()), movement.getXRot(player.getXRot()), false, false
      );
      try {
         PacketUtils.sendPacketNoEvent(replacement);
         event.setCancelled(true);
         player.setPos(x, y, z);
         player.setOnGround(false);
         player.horizontalCollision = false;
         player.minorHorizontalCollision = false;
         player.verticalCollision = false;
         player.verticalCollisionBelow = false;
         player.resetFallDistance();
         // Apply next tick: a correction replayed during packet flushing can precede vanilla's cache write.
         forcePositionUpdate = true;
      } finally {
         finishCycle();
      }
   }

   private static boolean isFalling(LocalPlayer player) {
      return !player.onGround()
         && !player.isPassenger()
         && !player.getAbilities().mayfly
         && !player.getAbilities().flying
         && !player.isFallFlying()
         && !player.isInWater()
         && !player.isInLava()
         && !player.onClimbable()
         && player.getDeltaMovement().y < 0.0;
   }

   private boolean wouldTakeFallDamage(LocalPlayer player) {
      if (player.getType().is(EntityTypeTags.FALL_DAMAGE_IMMUNE)) {
         return false;
      }
      float predictedFallDistance = (float)(player.fallDistance + Math.max(0.0, -player.getDeltaMovement().y));
      if (predictedFallDistance < fallDistance.getValue().floatValue()) {
         return false;
      }

      // Match 1.21.4's float subtraction and upward damage rounding.
      float baseDamage = predictedFallDistance - (float)player.getAttributeValue(Attributes.SAFE_FALL_DISTANCE);
      return Math.ceil(baseDamage * player.getAttributeValue(Attributes.FALL_DAMAGE_MULTIPLIER)) > 0.0;
   }

   private void finishCycle() {
      state = State.IDLE;
      stateTicks = 0;
      correctionId = 0;
   }

   private void resetTracking() {
      trackedPlayer = null;
      forcePositionUpdate = false;
      finishCycle();
   }
}
