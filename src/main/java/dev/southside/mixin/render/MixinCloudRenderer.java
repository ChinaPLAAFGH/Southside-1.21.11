package dev.southside.mixin.render;

import dev.southside.module.impl.render.BrokenClouds;
import dev.southside.utils.render.BrokenCloudRenderer;
import java.util.Optional;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.renderer.CloudRenderer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CloudRenderer.class)
public abstract class MixinCloudRenderer {
    @Unique private final BrokenCloudRenderer southside$brokenClouds = new BrokenCloudRenderer();

    @Inject(method = "apply(Ljava/util/Optional;Lnet/minecraft/server/packs/resources/ResourceManager;Lnet/minecraft/util/profiling/ProfilerFiller;)V", at = @At("RETURN"))
    private void southside$reloadPattern(Optional<?> texture, ResourceManager resources, ProfilerFiller profiler, CallbackInfo ci) {
        southside$brokenClouds.reload(resources);
    }

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void southside$renderStrips(int color, CloudStatus mode, float cloudHeight, Vec3 camera,
                                      long ticks, float partialTick, CallbackInfo ci) {
        if (mode != CloudStatus.FAST || !BrokenClouds.shouldRender()) return;
        southside$brokenClouds.render(color, cloudHeight, camera, ticks, partialTick);
        ci.cancel();
    }

    @Inject(method = "close", at = @At("HEAD"))
    private void southside$closeClouds(CallbackInfo ci) {
        southside$brokenClouds.close();
    }
}
