package dev.southside.mixin.render;

import dev.southside.mixininterfaces.EntityRenderStateAccessor;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin({EntityRenderState.class})
public class MixinEntityRenderState implements EntityRenderStateAccessor {
   @Unique
   private Entity x;

   @Override
   public void setEntity(Entity entity) {
      this.x = entity;
   }

   @Override
   public Entity getEntity() {
      return this.x;
   }
}
