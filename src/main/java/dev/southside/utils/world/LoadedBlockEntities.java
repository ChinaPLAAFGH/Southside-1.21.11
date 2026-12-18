package dev.southside.utils.world;

import dev.southside.utils.MinecraftInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;

public class LoadedBlockEntities {
   public static Iterable<BlockEntity> all() {
      return BlockEntityIterator::new;
   }

   public static boolean isBlockPosAir(BlockPos blockPos) {
      return MinecraftInstance.client.player != null && MinecraftInstance.client.level != null
         ? MinecraftInstance.client.level.getBlockState(blockPos).isAir()
         : false;
   }
}
