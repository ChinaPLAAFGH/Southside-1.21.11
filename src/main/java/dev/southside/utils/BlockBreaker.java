package dev.southside.utils;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public final class BlockBreaker implements MinecraftInstance {
   private BlockPos targetPos;
   private Direction targetFace = Direction.UP;
   private float progress;
   private boolean breaking;
   private long cooldownMillis;
   private long nextBreakTime;
   private BlockBreakListener listener;
   private long minimumCooldownMillis;
   private boolean swung;

   private static boolean hasWorld() {
      return Minecraft.getInstance() != null
         && Minecraft.getInstance().player != null
         && Minecraft.getInstance().level != null;
   }

   private void sendActionPacket(Action action, BlockPos position, Direction face) {
      if (client.player != null && client.gameMode != null && client.level != null) {
         client.gameMode.startPrediction(client.level,
            sequence -> new ServerboundPlayerActionPacket(action, position, face, sequence));
      }
   }

   private void scheduleCooldown() {
      nextBreakTime = System.currentTimeMillis() + Math.max(cooldownMillis, minimumCooldownMillis);
   }

   public boolean startBreaking(BlockPos position, Direction face, long cooldownMillis, @Nullable BlockBreakListener listener) {
      if (!hasWorld() || client.gameMode == null || position == null || face == null) {
         return false;
      }
      if (System.currentTimeMillis() < nextBreakTime) {
         return false;
      }
      LocalPlayer player = client.player;
      if (player == null) {
         return false;
      }
      BlockState state = client.level.getBlockState(position);
      if (state.isAir()) {
         return false;
      }
      if (breaking && position.equals(targetPos) && face == targetFace) {
         return true;
      }
      if (breaking) {
         abortBreaking();
      }

      targetPos = position.immutable();
      targetFace = face;
      progress = 0.0F;
      breaking = true;
      this.cooldownMillis = Math.max(0L, cooldownMillis);
      this.listener = listener;
      minimumCooldownMillis = getMinimumCooldownMillis(player);
      swung = false;
      sendActionPacket(Action.START_DESTROY_BLOCK, targetPos, targetFace);
      float delta = state.getDestroyProgress(player, player.level(), targetPos);
      if (player.getAbilities().instabuild || delta >= 1.0F) {
         player.swing(InteractionHand.MAIN_HAND);
         swung = true;
         progress = 1.0F;
         finishBreaking(state);
      }
      return true;
   }

   public void abortBreaking() {
      if (breaking && targetPos != null && targetFace != null && client.player != null) {
         if (!swung && client.player != null) {
            client.player.swing(InteractionHand.MAIN_HAND);
         }
         sendActionPacket(Action.ABORT_DESTROY_BLOCK, targetPos, targetFace);
         client.level.destroyBlockProgress(client.player.getId(), targetPos, -1);
         scheduleCooldown();
      }
      reset();
   }

   public BlockPos getTargetPos() {
      return targetPos;
   }

   public boolean isBreakingAt(BlockPos position) {
      return breaking && targetPos != null && targetPos.equals(position);
   }

   public boolean isBreaking() {
      return breaking;
   }

   private static long getMinimumCooldownMillis(LocalPlayer player) {
      return player.getAbilities().instabuild ? 50L : 250L;
   }

   public void tickBreaking() {
      if (!breaking || !hasWorld() || targetPos == null || targetFace == null) {
         return;
      }
      BlockState state = client.level.getBlockState(targetPos);
      LocalPlayer player = client.player;
      if (player == null || client.gameMode == null) {
         abortBreaking();
         return;
      }
      if (state.isAir()) {
         abortBreaking();
         return;
      }
      float delta = state.getDestroyProgress(player, player.level(), targetPos);
      if (delta <= 0.0F) {
         return;
      }
      player.swing(InteractionHand.MAIN_HAND);
      swung = true;
      progress += delta;
      client.level.destroyBlockProgress(player.getId(), targetPos, (int) (progress * 10.0F) - 1);
      if (progress >= 1.0F) {
         finishBreaking(state);
      }
   }

   private void finishBreaking(BlockState state) {
      if (client.player != null && client.gameMode != null && targetPos != null && targetFace != null) {
         if (!swung && client.player != null) {
            client.player.swing(InteractionHand.MAIN_HAND);
            swung = true;
         }
         sendActionPacket(Action.STOP_DESTROY_BLOCK, targetPos, targetFace);
         client.gameMode.destroyBlock(targetPos);
         client.level.destroyBlockProgress(client.player.getId(), targetPos, -1);
         scheduleCooldown();
         if (listener != null) {
            listener.onBlockBroken(targetPos, state);
         }
      }
      reset();
   }

   public void reset() {
      breaking = false;
      progress = 0.0F;
      targetPos = null;
      targetFace = Direction.UP;
      listener = null;
      minimumCooldownMillis = 0L;
      swung = false;
   }

   public interface BlockBreakListener {
      void onBlockBroken(BlockPos position, BlockState state);
   }
}
