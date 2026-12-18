package dev.southside.event.events;

import dev.southside.event.Event;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

public class EntityCollisionEvent extends Event {
   public BlockState blockState;
   public Level world;
   public BlockPos blockPos;
   public Entity entity;

   public void setBlockState(BlockState blockState) {
      this.blockState = blockState;
   }

   public EntityCollisionEvent(BlockState blockState, Level world, BlockPos blockPos, Entity entity) {
      this.blockState = blockState;
      this.world = world;
      this.blockPos = blockPos;
      this.entity = entity;
   }

   public Entity getEntity() {
      return this.entity;
   }

   public void setBlockPos(BlockPos blockPos) {
      this.blockPos = blockPos;
   }

   public void setWorld(Level world) {
      this.world = world;
   }

   public BlockState getBlockState() {
      return this.blockState;
   }

   public BlockPos getBlockPos() {
      return this.blockPos;
   }

   public void setEntity(Entity entity) {
      this.entity = entity;
   }

   public Level getWorld() {
      return this.world;
   }
}
