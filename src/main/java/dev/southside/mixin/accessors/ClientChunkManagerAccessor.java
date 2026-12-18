package dev.southside.mixin.accessors;

import net.minecraft.client.multiplayer.ClientChunkCache;
import net.minecraft.client.multiplayer.ClientChunkCache.Storage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin({ClientChunkCache.class})
public interface ClientChunkManagerAccessor {
   @Accessor("storage")
   Storage getChunks();
}
