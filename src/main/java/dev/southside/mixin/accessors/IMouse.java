package dev.southside.mixin.accessors;

import net.minecraft.client.MouseHandler;
import net.minecraft.client.ScrollWheelHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin({MouseHandler.class})
public interface IMouse {
   @Accessor("accumulatedDY")
   double getCursorDeltaY();

   @Accessor("accumulatedDX")
   double getCursorDeltaX();

   @Accessor("scrollWheelHandler")
   ScrollWheelHandler getScroller();
}
