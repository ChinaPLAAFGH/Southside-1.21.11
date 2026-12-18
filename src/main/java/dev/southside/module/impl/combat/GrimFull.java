package dev.southside.module.impl.combat;

import dev.southside.Southside;
import dev.southside.orbit.EventHandler;
import dev.southside.event.events.MovementInputEvent;
import dev.southside.event.events.PacketEvent;
import dev.southside.event.events.RotationAppliedEvent;
import dev.southside.event.events.RotationEvent;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.module.impl.misc.AutoGApple;
import dev.southside.utils.misc.Pair;
import dev.southside.utils.types.Rotation;
import dev.southside.utils.player.MovementUtils;
import dev.southside.manager.ServerPacketManager;
import dev.southside.utils.rotation.RotationUtils;
import dev.southside.utils.raytrace.ClientRayTraceUtil;
import java.util.concurrent.LinkedBlockingQueue;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ServerboundKeepAlivePacket;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public class GrimFull extends Module {
   private boolean knockbackPending;
   private boolean supportFound;
   private boolean discardQueuedVelocity;

   public GrimFull() {
      super(Category.Combat, "GrimFull");
   }

   private boolean isSignificantKnockback(ClientboundSetEntityMotionPacket packet) {
      return !AutoGApple.appleUsed && new Vec3(packet.getMovement().x, 0.0, packet.getMovement().z).length() >= 0.15;
   }

   private boolean isUnderPlayer(BlockPos pos) {
      return pos != null && new AABB(pos.above()).intersects(minecraftClient.player.getBoundingBox());
   }

   private BlockHitResult raycastBelowPlayer() {
      return ClientRayTraceUtil.getFacedBlock(minecraftClient.player.getYRot(), 90.0F, ClientRayTraceUtil::isIgnoredBlock);
   }

   @EventHandler
   public void onKeyboardInputTick(MovementInputEvent event) {
      if (this.knockbackPending && MovementUtils.cancelMove) {
         event.setSneak(true);
      }
   }

   @EventHandler
   public void onPreInputTick(RotationAppliedEvent event) {
      if (!this.knockbackPending || !this.supportFound || minecraftClient.player == null
         || minecraftClient.level == null || minecraftClient.gameMode == null) {
         return;
      }
      this.sendChatInfo("send");
      this.supportFound = false;
      BlockHitResult hit = this.raycastBelowPlayer();
      if (hit != null) {
         minecraftClient.gameMode.useItemOn(minecraftClient.player, InteractionHand.MAIN_HAND, hit);
      }
   }

   @EventHandler
   public void onUpdate(RotationEvent event) {
      if (this.discardQueuedVelocity) {
         this.flushWithoutVelocityUpdates();
      }
      if (!this.knockbackPending || minecraftClient.player == null || minecraftClient.level == null) {
         return;
      }
      BlockHitResult hit = this.raycastBelowPlayer();
      if (hit != null && this.isUnderPlayer(hit.getBlockPos()) && minecraftClient.player.onGround()) {
         if (!this.supportFound) {
            this.sendChatInfo("found");
            this.supportFound = true;
            Rotation rotation = new Rotation(minecraftClient.player.getYRot(), 90.0F);
            RotationUtils.rotationList.add(new Pair<>(rotation, Integer.MAX_VALUE));
         }
         this.holdPlayerVelocity();
      }
   }

   private void holdPlayerVelocity() {
      if (Minecraft.getInstance() == null || Minecraft.getInstance().player == null || Minecraft.getInstance().level == null) {
         return;
      }
      if (MovementUtils.mc.player.getDeltaMovement() != null
         && !MovementUtils.externalOverride
         && MovementUtils.mc.player != null
         && !MovementUtils.cancelMove) {
         MovementUtils.cancelMove = true;
         MovementUtils.savedVelocity = MovementUtils.mc.player.getDeltaMovement();
         MovementUtils.savedFallDistance = MovementUtils.mc.player.fallDistance;
      }
   }

   private void flushWithoutVelocityUpdates() {
      if (ServerPacketManager.client.getConnection() == null) {
         ServerPacketManager.releaseAll();
         return;
      }
      while (true) {
         LinkedBlockingQueue<Object> queue = ServerPacketManager.packetQueue;
         Packet<?> packet;
         synchronized (queue) {
            Object queued = ServerPacketManager.packetQueue.poll();
            if (queued instanceof Packet<?> queuedPacket) {
               packet = queuedPacket;
            } else if (queued instanceof Runnable action) {
               action.run();
               continue;
            } else {
               ServerPacketManager.deSyncing = false;
               ServerPacketManager.deSyncTick = 0;
               break;
            }
         }
         if (packet instanceof ServerboundKeepAlivePacket) {
            ServerPacketManager.deSyncTick = Math.max(0, ServerPacketManager.deSyncTick - 1);
         } else if (!(packet instanceof ClientboundSetEntityMotionPacket)) {
            MovementUtils.onPacketReceived(packet);
            try {
               ServerPacketManager.applyQueuedPacket(packet);
            } catch (Exception exception) {
               Southside.LOGGER.error("Unexpected error in GrimFull", exception);
            }
         }
      }
   }

   @EventHandler
   public void onPacket(PacketEvent event) {
      if (minecraftClient.player == null || minecraftClient.level == null) {
         return;
      }
      Packet<?> packet = event.getPacket();
      if (!event.isCancelled() && packet instanceof ClientboundSetEntityMotionPacket velocity
         && velocity.getId() == minecraftClient.player.getId() && this.isSignificantKnockback(velocity)) {
         BlockHitResult hit = this.raycastBelowPlayer();
         if (hit != null && this.isUnderPlayer(hit.getBlockPos())) {
            this.knockbackPending = true;
            this.sendChatInfo("kb");
         }
      }
      if (packet instanceof ClientboundBlockUpdatePacket update && update.getPos() != null
         && minecraftClient.player.onGround() && this.isUnderPlayer(update.getPos())) {
         this.sendChatInfo("received");
         this.discardQueuedVelocity = true;
         this.knockbackPending = false;
      }
   }
}
