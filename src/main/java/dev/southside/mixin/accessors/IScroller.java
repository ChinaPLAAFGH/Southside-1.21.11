package dev.southside.mixin.accessors;

import net.minecraft.client.ScrollWheelHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin({ScrollWheelHandler.class})
public interface IScroller {
   @Accessor("accumulatedScrollY")
   double getCumulVertical();

   @Accessor("accumulatedScrollX")
   double getCumulHorizontal();
}
