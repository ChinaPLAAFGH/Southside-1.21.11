package dev.southside.module.impl.player;

import cc.polyfrost.oneconfig.config.options.impl.Slider;
import dev.southside.event.Stage;
import dev.southside.event.events.TickEvent;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.orbit.EventHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

public class AntiWeb extends Module {
   public final Slider recycleTick = new Slider("Recycle Tick", 10, 5, 20, 1);

   private BlockPos waterPlacement;
   private int recycleTicks;

   public AntiWeb() {
      super(Category.Player, "AntiWeb", "Anti Webs");
   }

   @Override
   public void onDisable() {
      super.onDisable();
      waterPlacement = null;
      recycleTicks = 0;
   }

   @EventHandler
   public void onTick(TickEvent event) {
      if (event.getState() != Stage.PRE || mc.player == null || mc.level == null) {
         return;
      }
      BlockPos playerPosition = mc.player.blockPosition();
      if (waterPlacement == null && mc.level.getBlockState(playerPosition).is(Blocks.COBWEB)) {
         placeWater(playerPosition);
      } else if (waterPlacement != null) {
         recycleTicks++;
         if (recycleTicks >= recycleTick.getValue().intValue() || !hasNearbyCobweb(mc.level, waterPlacement)) {
            collectWater();
         }
      }
   }

   private void placeWater(BlockPos cobwebPosition) {
      int bucketSlot = findHotbarSlot(Items.WATER_BUCKET);
      if (bucketSlot == -1) {
         return;
      }
      BlockPos placement = findPlacement(mc.level, cobwebPosition);
      if (placement != null && useBucketLookingDown(bucketSlot)) {
         waterPlacement = placement;
         recycleTicks = 0;
      }
   }

   private void collectWater() {
      int bucketSlot = findHotbarSlot(Items.BUCKET);
      if (bucketSlot != -1 && useBucketLookingDown(bucketSlot)) {
         waterPlacement = null;
         recycleTicks = 0;
      }
   }

   private boolean useBucketLookingDown(int slot) {
      if (mc.player == null || mc.gameMode == null) {
         return false;
      }
      int previousSlot = mc.player.getInventory().getSelectedSlot();
      float previousPitch = mc.player.getXRot();
      try {
         mc.player.getInventory().setSelectedSlot(slot);
         mc.player.setXRot(90.0F);
         mc.startUseItem();
         return true;
      } finally {
         mc.player.setXRot(previousPitch);
         mc.player.getInventory().setSelectedSlot(previousSlot);
      }
   }

   private int findHotbarSlot(Item item) {
      for (int slot = 0; slot < 9; slot++) {
         if (mc.player.getInventory().getItem(slot).getItem() == item) {
            return slot;
         }
      }
      return -1;
   }

   private static BlockPos findPlacement(Level world, BlockPos cobwebPosition) {
      BlockPos[] candidates = {
         cobwebPosition.above(), cobwebPosition.north(), cobwebPosition.south(), cobwebPosition.east(), cobwebPosition.west(),
         cobwebPosition.above().north(), cobwebPosition.above().south(), cobwebPosition.above().east(), cobwebPosition.above().west()
      };
      for (BlockPos candidate : candidates) {
         if (world.getBlockState(candidate).isAir() && !world.getBlockState(candidate.below()).isAir()) {
            return candidate;
         }
      }
      return null;
   }

   private static boolean hasNearbyCobweb(Level world, BlockPos center) {
      BlockPos.MutableBlockPos position = new BlockPos.MutableBlockPos();
      for (int x = -1; x <= 1; x++) {
         for (int y = -1; y <= 1; y++) {
            for (int z = -1; z <= 1; z++) {
               position.set(center.getX() + x, center.getY() + y, center.getZ() + z);
               if (world.getBlockState(position).is(Blocks.COBWEB)) {
                  return true;
               }
            }
         }
      }
      return false;
   }
}
