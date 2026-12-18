package dev.southside.mixin.accessors;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
@Mixin(net.minecraft.client.renderer.PostPass.class)
public interface PostPassAccessor {
    @Accessor("customUniforms") java.util.Map<String, com.mojang.blaze3d.buffers.GpuBuffer> southside$customUniforms();
}
