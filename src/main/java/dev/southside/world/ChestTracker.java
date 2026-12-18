package dev.southside.world;

import dev.southside.orbit.EventHandler;
import dev.southside.event.events.PacketEvent;
import dev.southside.event.events.SetWorldEvent;
import dev.southside.utils.ChatLogger;
import dev.southside.utils.MinecraftInstance;
import java.util.LinkedHashSet;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.LinkedBlockingQueue;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundBlockEventPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;

public class ChestTracker implements MinecraftInstance, ChatLogger {
   public Queue pendingOpenChests = new LinkedBlockingQueue();
   public Queue<BlockPos> openedChests = new LinkedBlockingQueue<>();
   public Set openedChestHistory = new LinkedHashSet();
   public Set chestPositions = new LinkedHashSet();

   public void markChestEvent(BlockPos blockPos) {
      if (this.pendingOpenChests.remove(blockPos)) {
         this.openedChests.offer(blockPos);
      } else if (!this.openedChests.contains(blockPos)) {
         this.chestPositions.add(blockPos);
      }
   }

   public BlockPos getFrontChestPos() {
      Screen currentScreen = client.screen;
      return currentScreen instanceof ContainerScreen && !this.openedChests.isEmpty() ? this.openedChests.peek() : null;
   }

   public Set getChestPositions() {
      return this.chestPositions;
   }

   @EventHandler
   public void onSetWorld(SetWorldEvent setWorldEvent) {
      this.pendingOpenChests.clear();
      this.openedChestHistory.clear();
      this.chestPositions.clear();
      this.openedChests.clear();
   }

   public void flushOpenedChests() {
      while (!this.openedChests.isEmpty()) {
         BlockPos blockPos = this.openedChests.poll();
         if (blockPos != null) {
            this.openedChestHistory.add(blockPos);
            if (this.openedChests.remove(blockPos)) {
               this.openedChestHistory.add(blockPos);
            }

            this.chestPositions.add(blockPos);
         }
      }
   }

   public Queue getPendingOpenChests() {
      return this.pendingOpenChests;
   }

   public Queue<BlockPos> getOpenedChests() {
      return this.openedChests;
   }

   public Set getOpenedChestHistory() {
      return this.openedChestHistory;
   }

   @EventHandler
   public void onPacket(PacketEvent packetEvent) {
      if (packetEvent.getPacket() instanceof ClientboundBlockEventPacket blockEventS2CPacket) {
         if (client.level != null) {
            BlockState blockState = client.level.getBlockState(blockEventS2CPacket.getPos());
            if (blockState.getBlock() instanceof ChestBlock && blockEventS2CPacket.getB0() == 1 && blockEventS2CPacket.getB1() == 1) {
               this.markChestEvent(blockEventS2CPacket.getPos());
            }
         }
      } else if (packetEvent.getPacket() instanceof ServerboundUseItemOnPacket playerInteractBlockC2SPacket) {
         BlockPos blockPos = playerInteractBlockC2SPacket.getHitResult().getBlockPos();
         if (client.level != null) {
            BlockState blockState2 = client.level.getBlockState(blockPos);
            if (blockState2.getBlock() instanceof ChestBlock) {
               if (!this.openedChests.contains(blockPos) && !this.pendingOpenChests.contains(blockPos)) {
                  this.pendingOpenChests.offer(blockPos);
               }
            }
         }
      }
   }
}
