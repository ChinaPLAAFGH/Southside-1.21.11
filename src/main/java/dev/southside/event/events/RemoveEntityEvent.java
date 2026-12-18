package dev.southside.event.events;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Entity.RemovalReason;
import net.minecraft.world.level.Level;

public class RemoveEntityEvent {
   public Entity entity;
   public RemovalReason removalReason;
   public Level world;

   public RemoveEntityEvent(Entity entity, RemovalReason removalReason, Level world) {
      this.entity = entity;
      this.removalReason = removalReason;
      this.world = world;
   }
}
