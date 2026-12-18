package dev.southside.utils;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public final class BlockBreakingUtil implements MinecraftInstance {
   private static BlockPos currentBlock;
   private static Direction currentFace;
   private static boolean breaking;
   private static float progress;

   private BlockBreakingUtil() {
   }

   private static void sendAction(Action action, BlockPos position, Direction face) {
      sendAction(action, position, face, false);
   }

   private static void sendAction(Action action, BlockPos position, Direction face, boolean predictDestruction) {
      if (client.gameMode != null && client.level != null) {
         client.gameMode.startPrediction(client.level, sequence -> {
            // The changed block (including the other bed half) must be retained until this sequence is acknowledged.
            if (predictDestruction) {
               client.gameMode.destroyBlock(position);
            }
            return new ServerboundPlayerActionPacket(action, position, face, sequence);
         });
      }
   }

   public static void startBreaking(BlockHitResult hit) {
      if (hit == null || client.player == null || client.gameMode == null || client.level == null) {
         return;
      }
      BlockPos targetPos = hit.getBlockPos();
      Direction targetFace = hit.getDirection();
      BlockState state = client.level.getBlockState(targetPos);
      if (state.isAir() || state.getDestroySpeed(client.level, targetPos) < 0.0F) {
         return;
      }
      if (currentBlock == null || !currentBlock.equals(targetPos) || currentFace != targetFace) {
         abortBreak();
         currentBlock = targetPos.immutable();
         currentFace = targetFace;
         progress = 0.0F;
      }
      if (!breaking) {
         client.player.swing(InteractionHand.MAIN_HAND);
         sendAction(Action.START_DESTROY_BLOCK, currentBlock, currentFace);
         breaking = true;
      }
   }

   public static void breakInstantly(BlockHitResult hit) {
      if (hit == null || client.player == null || client.gameMode == null || client.level == null) {
         return;
      }
      BlockPos targetPos = hit.getBlockPos();
      Direction targetFace = hit.getDirection();
      BlockState state = client.level.getBlockState(targetPos);
      if (state.isAir() || state.getDestroySpeed(client.level, targetPos) < 0.0F) {
         reset();
         return;
      }
      if (currentBlock == null || !currentBlock.equals(targetPos) || currentFace != targetFace) {
         currentBlock = targetPos.immutable();
         currentFace = targetFace;
      }
      client.player.swing(InteractionHand.MAIN_HAND);
      sendAction(Action.STOP_DESTROY_BLOCK, currentBlock, currentFace, true);
      client.level.destroyBlockProgress(client.player.getId(), currentBlock, -1);
      reset();
   }

   public static void breakBlock(BlockHitResult hit, boolean forceInstant) {
      if (hit == null || client.player == null || client.gameMode == null || client.level == null) {
         return;
      }
      BlockPos targetPos = hit.getBlockPos();
      Direction targetFace = hit.getDirection();
      BlockState state = client.level.getBlockState(targetPos);
      if (state.isAir() || state.getDestroySpeed(client.level, targetPos) < 0.0F) {
         return;
      }
      if (currentBlock == null || !currentBlock.equals(targetPos) || currentFace != targetFace) {
         abortBreak();
         currentBlock = targetPos.immutable();
         currentFace = targetFace;
         breaking = false;
         progress = 0.0F;
      }

      if (!forceInstant && !client.player.getAbilities().instabuild) {
         if (!breaking) {
            sendAction(Action.START_DESTROY_BLOCK, currentBlock, currentFace);
            breaking = true;
         }
         float delta = state.getDestroyProgress(client.player, client.player.level(), currentBlock);
         if (delta <= 0.0F) {
            return;
         }
         client.player.swing(InteractionHand.MAIN_HAND);
         progress += delta;
         client.level.destroyBlockProgress(client.player.getId(), currentBlock, Math.max(0, (int) (progress * 10.0F) - 1));
         if (progress >= 1.0F) {
            sendAction(Action.STOP_DESTROY_BLOCK, currentBlock, currentFace, true);
            client.level.destroyBlockProgress(client.player.getId(), currentBlock, -1);
            reset();
         }
      } else {
         client.player.swing(InteractionHand.MAIN_HAND);
         sendAction(Action.START_DESTROY_BLOCK, targetPos, targetFace);
         sendAction(Action.STOP_DESTROY_BLOCK, targetPos, targetFace, true);
         client.level.destroyBlockProgress(client.player.getId(), targetPos, -1);
         reset();
      }
   }

   public static void reset() {
      currentBlock = null;
      currentFace = null;
      breaking = false;
      progress = 0.0F;
   }

   public static void abortBreak() {
      if (client.player != null && client.gameMode != null && client.level != null
            && breaking && currentBlock != null && !client.level.getBlockState(currentBlock).isAir()) {
         sendAction(Action.ABORT_DESTROY_BLOCK, currentBlock, currentFace != null ? currentFace : Direction.UP);
         client.level.destroyBlockProgress(client.player.getId(), currentBlock, -1);
      }
      reset();
   }
}
