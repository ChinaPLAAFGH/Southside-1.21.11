package dev.southside.mixininterfaces;

import net.minecraft.world.phys.Vec3;

public interface PositionAccess {
   Vec3 getInterpolatedPosition();

   void setInterpolatedPosition(Vec3 position);

   Vec3 getTargetPosition();

   void setTargetPosition(Vec3 position);

   int getInterpolationTicks();

   void setInterpolationTicks(int ticks);
}
