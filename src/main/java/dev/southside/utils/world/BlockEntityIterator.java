package dev.southside.utils.world;

import dev.southside.mixin.accessors.ChunkAccessor;
import java.util.Iterator;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.ChunkAccess;

public class BlockEntityIterator implements Iterator<BlockEntity> {
   public final Iterator<ChunkAccess> chunkIterator = new ChunkIterator(false);
   public Iterator<BlockEntity> blockEntityIterator;

   public BlockEntityIterator() {
      findNextChunk();
   }

   public void findNextChunk() {
      while (chunkIterator.hasNext()) {
         var blockEntities = ((ChunkAccessor)chunkIterator.next()).getBlockEntities();
         if (!blockEntities.isEmpty()) {
            blockEntityIterator = blockEntities.values().iterator();
            return;
         }
      }
   }

   @Override
   public boolean hasNext() {
      if (blockEntityIterator == null) {
         return false;
      }
      if (blockEntityIterator.hasNext()) {
         return true;
      }
      findNextChunk();
      return blockEntityIterator.hasNext();
   }

   @Override
   public BlockEntity next() {
      return blockEntityIterator.next();
   }
}
