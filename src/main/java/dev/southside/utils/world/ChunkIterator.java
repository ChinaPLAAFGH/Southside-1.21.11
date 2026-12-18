package dev.southside.utils.world;

import dev.southside.mixin.accessors.ClientChunkManagerAccessor;
import dev.southside.mixin.accessors.ClientChunkMapAccessor;
import dev.southside.utils.MinecraftInstance;
import java.util.Iterator;
import net.minecraft.client.multiplayer.ClientChunkCache;
import net.minecraft.world.level.chunk.ChunkAccess;

public class ChunkIterator implements Iterator<ChunkAccess> {
   public final ClientChunkMapAccessor chunkMap = asClientChunkMap(
      ((ClientChunkManagerAccessor)MinecraftInstance.client.level.getChunkSource()).getChunks()
   );

   static ClientChunkMapAccessor asClientChunkMap(ClientChunkCache.Storage clientChunkMap) {
      return (ClientChunkMapAccessor)(Object)clientChunkMap;
   }

   public final boolean requireLoadedNeighbors;
   public int index = 0;
   public ChunkAccess currentChunk;

   @Override
   public ChunkAccess next() {
      return this.advance();
   }

   public boolean hasLoadedNeighbors(ChunkAccess chunk) {
      int chunkX = chunk.getPos().x;
      int chunkZ = chunk.getPos().z;
      return MinecraftInstance.client.level.getChunkSource().hasChunk(chunkX + 1, chunkZ)
         && MinecraftInstance.client.level.getChunkSource().hasChunk(chunkX - 1, chunkZ)
         && MinecraftInstance.client.level.getChunkSource().hasChunk(chunkX, chunkZ + 1)
         && MinecraftInstance.client.level.getChunkSource().hasChunk(chunkX, chunkZ - 1);
   }

   public ChunkAccess advance() {
      ChunkAccess currentChunk = this.currentChunk;
      this.currentChunk = null;

      while (this.index < this.chunkMap.getChunks().length()) {
         this.currentChunk = this.chunkMap.getChunks().get(this.index++);
         if (this.currentChunk != null && (!this.requireLoadedNeighbors || this.hasLoadedNeighbors(this.currentChunk))) {
            break;
         }
      }

      return currentChunk;
   }

   public ChunkIterator(boolean requireLoadedNeighbors) {
      this.requireLoadedNeighbors = requireLoadedNeighbors;
      this.advance();
   }

   @Override
   public boolean hasNext() {
      return this.currentChunk != null;
   }
}
