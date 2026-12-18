package dev.southside.utils.player;

import dev.southside.utils.MinecraftInstance;
import dev.southside.utils.misc.Pair;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.AirBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.FurnaceBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.TntBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class VoidUtil {
   public static boolean hasNonCollidingBlockBelow(double maxDepth) {
      for (double depth = 0.0; depth < maxDepth; depth++) {
         BlockPos blockPos = BlockPos.containing(
            MinecraftInstance.client.player.getX(), MinecraftInstance.client.player.getY() - depth, MinecraftInstance.client.player.getZ()
         );
         BlockState blockState = MinecraftInstance.client.level.getBlockState(blockPos);
         if (!blockState.isAir()
            && !MinecraftInstance.client
               .level
               .getBlockCollisions(
                  MinecraftInstance.client.player,
                  new AABB(
                     (double)blockPos.getX(),
                     (double)blockPos.getY(),
                     (double)blockPos.getZ(),
                     (double)(blockPos.getX() + 1),
                     (double)(blockPos.getY() + 1),
                     (double)(blockPos.getZ() + 1)
                  )
               )
               .iterator()
               .hasNext()) {
            return true;
         }
      }

      return false;
   }

   public static boolean hasSupportBehind() {
      if (MinecraftInstance.client.player != null && MinecraftInstance.client.level != null) {
         Vec3 playerPosition = MinecraftInstance.client.player.position();
         BlockPos behindPosition = new BlockPos(
            (int)Math.floor(playerPosition.x + Math.sin(Math.toRadians(MinecraftInstance.client.player.getYRot())) * 0.8),
            (int)Math.floor(playerPosition.y),
            (int)Math.floor(playerPosition.z + -Math.cos(Math.toRadians(MinecraftInstance.client.player.getYRot())) * 0.8)
         );
         if (MinecraftInstance.client.level.getBlockState(behindPosition).getBlock() == Blocks.LAVA) {
            return false;
         } else {
            BlockPos belowPosition = behindPosition.below();
            BlockState belowState = MinecraftInstance.client.level.getBlockState(belowPosition);
            if (belowState.getBlock() == Blocks.LAVA) {
               return false;
            } else {
               if (belowState.isAir()) {
                  if (belowPosition.getY() < MinecraftInstance.client.level.getMinY()) {
                     return false;
                  }

                  if (MinecraftInstance.client.level.getBlockState(belowPosition.below()).isAir()) {
                     return belowPosition.below().getY() >= MinecraftInstance.client.level.getMinY()
                        && !MinecraftInstance.client.level.getBlockState(belowPosition.below().below()).isAir();
                  }
               }

               return true;
            }
         }
      } else {
         return true;
      }
   }

   public static boolean isTerrainBlockAt(Vec3 position) {
      return isTerrainBlock(MinecraftInstance.client.level.getBlockState(new BlockPos((int)position.x, (int)position.y, (int)position.z)).getBlock());
   }

   public static List<Pair<BlockPos, Block>> scanNearbyBlocks(int radius) {
      List<Pair<BlockPos, Block>> nearbyBlocks = new ArrayList<>();
      if (Minecraft.getInstance().level == null || Minecraft.getInstance().player == null) {
         return null;
      }

      for (int offsetX = -radius; offsetX <= radius; offsetX++) {
         for (int offsetY = -radius; offsetY <= radius; offsetY++) {
            for (int offsetZ = -radius; offsetZ <= radius; offsetZ++) {
               double playerX = Minecraft.getInstance().player.getX();
               double playerY = Minecraft.getInstance().player.getY();
               double playerZ = Minecraft.getInstance().player.getZ();
               BlockPos blockPos = new BlockPos(
                  (int)((double)offsetX + playerX), (int)((double)offsetY + playerY), (int)((double)offsetZ + playerZ)
               );
               nearbyBlocks.add(new Pair<>(blockPos, Minecraft.getInstance().level.getBlockState(blockPos).getBlock()));
            }
         }
      }

      return nearbyBlocks;
   }

   public static boolean isTerrainBlock(Block block) {
      return !(block instanceof LiquidBlock)
         && !(block instanceof AirBlock)
         && !(block instanceof ChestBlock)
         && !(block instanceof FurnaceBlock)
         && !(block instanceof LadderBlock)
         && !(block instanceof TntBlock);
   }
}
