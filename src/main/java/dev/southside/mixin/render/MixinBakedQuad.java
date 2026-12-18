package dev.southside.mixin.render;

import dev.southside.mixininterfaces.BakedQuadAccessor;
import net.minecraft.client.renderer.block.model.BakedQuad;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin({BakedQuad.class})
public abstract class MixinBakedQuad implements BakedQuadAccessor {
   @Override public float vertexX(int index) { return ((BakedQuad)(Object)this).position(index).x(); }
   @Override public float vertexY(int index) { return ((BakedQuad)(Object)this).position(index).y(); }
   @Override public float vertexZ(int index) { return ((BakedQuad)(Object)this).position(index).z(); }
}
