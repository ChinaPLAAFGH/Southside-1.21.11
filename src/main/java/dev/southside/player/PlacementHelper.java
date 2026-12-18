package dev.southside.player;

import dev.southside.utils.BlockData;

import dev.southside.utils.MinecraftInstance;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

public class PlacementHelper implements MinecraftInstance {
   public boolean isInvalidSupportPosition(Vec3 position, BlockPos playerPos, BlockPos candidate) {
      return this.distanceTo(position, candidate) > client.player.blockInteractionRange() || candidate.getY() >= playerPos.getY();
   }

   public boolean isPlaceable(BlockPos pos) {
      Block block = client.level.getBlockState(pos).getBlock();
      return !Arrays.asList(
         Blocks.ANVIL,
         Blocks.AIR,
         Blocks.WATER,
         Blocks.FIRE,
         Blocks.LAVA,
         Blocks.SKELETON_SKULL,
         Blocks.OAK_SIGN,
         Blocks.TRAPPED_CHEST,
         Blocks.CHEST,
         Blocks.ENCHANTING_TABLE,
         Blocks.ENDER_CHEST,
         Blocks.CRAFTING_TABLE,
         Blocks.COBWEB
      ).contains(block);
   }

   public BlockData findPlacementTarget(BlockPos targetPos, Vec3 position) {
      BlockData target = this.findAdjacentPlacement(targetPos);
      if (target == null) {
         BlockPos supportPos = this.findPlacementPos(position);
         if (supportPos == null) {
            return null;
         }

         Direction face = this.getPlaceSide(supportPos, position);
         if (face == null) {
            return null;
         }

         target = new BlockData(supportPos, face);
      }

      return this.isReplaceable(target.pos().relative(target.facing())) ? target : null;
   }

   public static double squaredDistance(BlockPos origin, BlockPos pos) {
      return pos.distSqr(origin);
   }

   public BlockData findPlacementTarget(Vec3 position, float targetY) {
      BlockPos currentPos = BlockPos.containing(position);
      if (!this.isReplaceable(currentPos)) {
         return null;
      }
      BlockPos targetPos = new BlockPos(currentPos.getX(), (int)targetY, currentPos.getZ());
      return this.findPlacementTarget(targetPos, position);
   }

   public static boolean isTargetOccupied(BlockData target) {
      return !client.level.getBlockState(target.pos().relative(target.facing())).isAir();
   }

   public float distanceTo(Vec3 position, BlockPos pos) {
      float x = (float)(position.x() - pos.getX());
      float y = (float)(position.y() - pos.getY());
      float z = (float)(position.z() - pos.getZ());
      return Mth.sqrt(x * x + y * y + z * z);
   }

   public Map<BlockPos, Block> searchBlocks(Vec3 position) {
      Map<BlockPos, Block> blocks = new HashMap<>();
      if (position == null) {
         return blocks;
      }
      for (int x = 5; x >= -4; x--) {
         for (int y = 5; y >= -4; y--) {
            for (int z = 5; z >= -4; z--) {
               BlockPos pos = new BlockPos((int)position.x() + x, (int)position.y() + y, (int)position.z() + z);
               Block block = this.getBlock(pos);
               if (block != null) {
                  blocks.put(pos, block);
               }
            }
         }
      }
      return blocks;
   }

   public static double squaredDistance(BlockPos origin, BlockData target) {
      return target.pos().distSqr(origin);
   }

   public BlockData findAdjacentPlacement(BlockPos pos) {
      if (this.isPlaceable(pos.offset(-1, 0, 0))) {
         return new BlockData(pos.offset(-1, 0, 0), Direction.EAST);
      } else if (this.isPlaceable(pos.offset(1, 0, 0))) {
         return new BlockData(pos.offset(1, 0, 0), Direction.WEST);
      } else if (this.isPlaceable(pos.offset(0, 0, 1))) {
         return new BlockData(pos.offset(0, 0, 1), Direction.NORTH);
      } else if (this.isPlaceable(pos.offset(0, 0, -1))) {
         return new BlockData(pos.offset(0, 0, -1), Direction.SOUTH);
      } else {
         return this.isPlaceable(pos.offset(0, -1, 0)) ? new BlockData(pos.offset(0, -1, 0), Direction.UP) : null;
      }
   }

   public BlockPos findPlacementPos(Vec3 position) {
      BlockPos playerPos = BlockPos.containing(position);
      ArrayList<BlockPos> candidates = new ArrayList<>();
      for (BlockPos pos : this.searchBlocks(position).keySet()) {
         if (this.isPlaceable(pos)) {
            candidates.add(pos);
         }
      }
      candidates.removeIf(pos -> this.isInvalidSupportPosition(position, playerPos, pos));
      candidates.sort(Comparator.comparingDouble(pos -> squaredDistance(playerPos, pos)));
      return candidates.isEmpty() ? null : candidates.getFirst();
   }

   public boolean isReplaceable(BlockPos blockPos) {
      return client.level != null && client.level.getBlockState(blockPos).isAir();
   }

   public Block getBlock(BlockPos blockPos) {
      return client.level.getBlockState(blockPos).getBlock();
   }

   public Direction getPlaceSide(BlockPos blockPos, Vec3 vec3d) {
      ArrayList<BlockData> placementTargets = new ArrayList<>();
      BlockPos blockPos2 = new BlockPos((int)Math.floor(vec3d.x()), (int)Math.floor(vec3d.y()), (int)Math.floor(vec3d.z()));
      if (this.isReplaceable(blockPos.east()) && !blockPos.east().equals(blockPos2)) {
         placementTargets.add(new BlockData(blockPos.east(), Direction.EAST));
      }

      if (this.isReplaceable(blockPos.north()) && !blockPos.north().equals(blockPos2)) {
         placementTargets.add(new BlockData(blockPos.north(), Direction.NORTH));
      }

      if (this.isReplaceable(blockPos.south()) && !blockPos.south().equals(blockPos2)) {
         placementTargets.add(new BlockData(blockPos.south(), Direction.SOUTH));
      }

      if (this.isReplaceable(blockPos.west()) && !blockPos.west().equals(blockPos2)) {
         placementTargets.add(new BlockData(blockPos.west(), Direction.WEST));
      }

      placementTargets.sort(Comparator.comparingDouble(target -> squaredDistance(blockPos2, target)));
      placementTargets.removeIf(PlacementHelper::isTargetOccupied);
      return placementTargets.isEmpty() ? null : placementTargets.getFirst().facing();
   }
}
