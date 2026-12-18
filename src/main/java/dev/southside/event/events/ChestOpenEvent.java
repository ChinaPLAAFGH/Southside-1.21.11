package dev.southside.event.events;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;

public class ChestOpenEvent {
   public Player player;
   public BlockPos pos;

   public BlockPos getPos() {
      return this.pos;
   }

   public Player getPlayer() {
      return this.player;
   }

   public ChestOpenEvent(Player playerEntity, BlockPos blockPos) {
      this.player = playerEntity;
      this.pos = blockPos;
   }
}
