package dev.southside.utils.trajectory;

import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public class MissHitResult extends HitResult {
   protected MissHitResult(Vec3 vec3d) {
      super(vec3d);
   }

   @Override
   public Type getType() {
      return Type.MISS;
   }
}
