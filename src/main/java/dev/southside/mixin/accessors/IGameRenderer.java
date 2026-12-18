package dev.southside.mixin.accessors;

import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin({GameRenderer.class})
public interface IGameRenderer {
   @Invoker("setPostEffect")
   void invokeSetPostProcessor(Identifier identifier);

   @Invoker("clearPostEffect")
   void invokeClearPostProcessor();
}
