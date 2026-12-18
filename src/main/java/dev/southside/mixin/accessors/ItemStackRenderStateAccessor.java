package dev.southside.mixin.accessors;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;
@Mixin(ItemStackRenderState.class)
public interface ItemStackRenderStateAccessor {
    @Invoker("firstLayer") ItemStackRenderState.LayerRenderState southside$firstLayer();
}
