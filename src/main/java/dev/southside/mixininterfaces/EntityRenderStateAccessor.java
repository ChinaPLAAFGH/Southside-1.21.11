package dev.southside.mixininterfaces;

import net.minecraft.world.entity.Entity;

public interface EntityRenderStateAccessor {
   void setEntity(Entity entity);

   Entity getEntity();
}
