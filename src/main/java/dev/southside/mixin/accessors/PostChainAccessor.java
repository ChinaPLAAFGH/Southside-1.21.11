package dev.southside.mixin.accessors;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
@Mixin(net.minecraft.client.renderer.PostChain.class)
public interface PostChainAccessor {
    @Accessor("passes") java.util.List<net.minecraft.client.renderer.PostPass> southside$passes();
}
