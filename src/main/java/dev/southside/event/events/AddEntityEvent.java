package dev.southside.event.events;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;

public class AddEntityEvent {
   public Entity entity;
   public Level world;

   public AddEntityEvent(Entity entity, Level world) {
      this.entity = entity;
      this.world = world;
   }
}
