package dev.southside.mixin.misc;

import dev.southside.mixininterfaces.MutableVec3d;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;

@Mixin({Vec3.class})
public abstract class MixinVec3d implements MutableVec3d {
   @Shadow
   @Final
   @Mutable
   public double x;
   @Shadow
   @Final
   @Mutable
   public double y;
   @Shadow
   @Final
   @Mutable
   public double z;

   @Override
   public void set(double x, double y, double z) {
      this.x = x;
      this.y = y;
      this.z = z;
   }
}
