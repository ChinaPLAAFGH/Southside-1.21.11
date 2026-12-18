package dev.southside.event.events;

import dev.southside.event.Event;
import dev.southside.event.Stage;
import net.minecraft.world.entity.Entity;

public class AttackEntityEvent extends Event {
   public Entity entity;
   public Stage phase;

   public AttackEntityEvent(Entity entity, Stage phase) {
      this.entity = entity;
      this.phase = phase;
   }
}
