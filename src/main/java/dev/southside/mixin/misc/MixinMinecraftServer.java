package dev.southside.mixin.misc;

import dev.southside.world.MenuIslandWorld;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import net.minecraft.server.level.progress.LevelLoadListener;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MinecraftServer.class)
public abstract class MixinMinecraftServer {
    @Shadow protected abstract void updateEffectiveRespawnData();
    /**
     * @author Southside
     * @reason Skip spawn region preparation for the throwaway menu island world
     */
    @Inject(method = "prepareLevels", at = @At("HEAD"), cancellable = true)
    private void skipPrepareStartRegionForIsland(CallbackInfo ci) {
        if (MenuIslandWorld.isJoining()) {
            var server = (MinecraftServer)(Object)this;
            // Skip the expensive initial chunks, but retain the current version's completion work.
            var progress = server.getLevelLoadListener();
            progress.start(LevelLoadListener.Stage.LOAD_INITIAL_CHUNKS, 0);
            progress.finish(LevelLoadListener.Stage.LOAD_INITIAL_CHUNKS);
            server.updateMobSpawningFlags();
            updateEffectiveRespawnData();
            ci.cancel();
        }
    }
}
