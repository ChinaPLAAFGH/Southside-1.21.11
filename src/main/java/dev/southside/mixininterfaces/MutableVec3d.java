package dev.southside.mixininterfaces;

import net.minecraft.core.Vec3i;
import org.joml.Vector3d;

public interface MutableVec3d {
   void set(double x, double y, double z);

   default void set(Vector3d vector) {
      this.set(vector.x, vector.y, vector.z);
   }

   default void set(Vec3i vector) {
      this.set(vector.getX(), vector.getY(), vector.getZ());
   }
}
