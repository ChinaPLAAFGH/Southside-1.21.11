package dev.southside.utils;

import dev.southside.event.Stage;
import dev.southside.event.events.SetWorldEvent;
import dev.southside.event.events.TickEvent;
import dev.southside.orbit.EventHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BedBlock;

public final class OwnBedTracker {
   public static final OwnBedTracker INSTANCE = new OwnBedTracker();
   private static final Minecraft CLIENT = Minecraft.getInstance();
   private static final int SEARCH_RADIUS = 20;
   private BlockPos bedPosition;

   private OwnBedTracker() {
   }

   public boolean isTracking() {
      return bedPosition != null;
   }

   public BlockPos getBedPos() {
      return bedPosition;
   }

   @EventHandler
   public void onSetWorld(SetWorldEvent event) {
      bedPosition = null;
   }

   @EventHandler
   public void onTick(TickEvent event) {
      if (event.getState() != Stage.PRE || CLIENT.player == null || CLIENT.level == null || bedPosition != null) {
         return;
      }
      if (!hasStartingSword()) {
         return;
      }

      BlockPos origin = CLIENT.player.blockPosition();
      for (int offsetX = -SEARCH_RADIUS; offsetX <= SEARCH_RADIUS; offsetX++) {
         for (int offsetY = -SEARCH_RADIUS; offsetY <= SEARCH_RADIUS; offsetY++) {
            for (int offsetZ = -SEARCH_RADIUS; offsetZ <= SEARCH_RADIUS; offsetZ++) {
               BlockPos candidate = origin.offset(offsetX, offsetY, offsetZ);
               if (CLIENT.level.getBlockState(candidate).getBlock() instanceof BedBlock) {
                  bedPosition = candidate;
                  return;
               }
            }
         }
      }
   }

   private boolean hasStartingSword() {
      for (int slot = 0; slot < 9; slot++) {
         if (CLIENT.player.getInventory().getItem(slot).getItem() == Items.WOODEN_SWORD) {
            return true;
         }
      }
      return false;
   }
}
