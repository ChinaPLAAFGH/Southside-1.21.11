package dev.southside.module.impl.world;

import cc.polyfrost.oneconfig.config.options.impl.Slider;
import cc.polyfrost.oneconfig.config.options.impl.Switch;
import dev.southside.Southside;
import dev.southside.orbit.EventHandler;
import dev.southside.event.events.PacketEvent;
import dev.southside.event.events.RotationEvent;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.module.ModuleManager;
import dev.southside.module.impl.combat.KillAura;
import dev.southside.module.impl.movement.StrafeFix;
import dev.southside.module.impl.player.Blink;
import dev.southside.utils.player.SlotUtils;
import dev.southside.utils.misc.Pair;
import dev.southside.utils.math.RandomUtils;
import dev.southside.utils.TimerUtil;
import dev.southside.utils.types.Rotation;
import dev.southside.utils.raytrace.RayCastUtils;
import dev.southside.utils.rotation.RotationUtils;
import dev.southside.world.ChestTracker;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ClientboundBlockEventPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.EnderChestBlock;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

public class ChestWreck extends Module {
   private static final List<Block> BLACKLISTED_BLOCKS = Arrays.asList(
      Blocks.ENCHANTING_TABLE, Blocks.CHEST, Blocks.ENDER_CHEST, Blocks.TRAPPED_CHEST, Blocks.TORCH,
      Blocks.STONE_PRESSURE_PLATE, Blocks.BAMBOO_PRESSURE_PLATE, Blocks.TNT, Blocks.REDSTONE_TORCH
   );
   public final Slider range = new Slider("Range", 4.0, 1.0, 8.0, 0.1);
   public final Slider minDelay = new Slider("Min Delay", 50, 0, 1000, 10);
   public final Slider maxDelay = new Slider("Max Delay", 150, 0, 1000, 10);
   public final Switch blockAllOpened = new Switch("Block All Opened", false);
   private final TimerUtil delayTimer = new TimerUtil();
   private final List<BlockPos> observedOpenedChests = new ArrayList<>();
   private BlockPlacementSlot placementSlot;
   private boolean previousSneakState;
   private boolean placingPending;
   private BlockPos pendingChest;
   private int previousSlot = -1;
   private long nextDelay;

   public ChestWreck() {
      super(Category.World, "ChestWreck", "esu");
   }

   @Override
   public void onEnable() {
      this.placingPending = false;
      this.previousSneakState = false;
      this.observedOpenedChests.clear();
      this.pendingChest = null;
      this.previousSlot = -1;
      this.placementSlot = null;
      this.updateDelay();
   }

   @EventHandler
   public void onUpdate(RotationEvent event) {
      if (minecraftClient.screen != null) {
         this.delayTimer.reset();
         return;
      }
      if (!this.delayTimer.hasPassed(this.nextDelay) || minecraftClient.player == null
         || minecraftClient.level == null || minecraftClient.gameMode == null) {
         return;
      }
      ModuleManager modules = Southside.INSTANCE.getModuleManager();
      if (KillAura.target != null && modules.getModuleByClass(KillAura.class).isEnabled()
         || minecraftClient.player.isUsingItem() || modules.getModuleByClass(Scaffold.class).isEnabled()
         || modules.getModuleByClass(Blink.class).isEnabled() || minecraftClient.player.hurtTime != 0) {
         this.delayTimer.reset();
         return;
      }
      if (this.placingPending && minecraftClient.player.input.keyPresses.shift()) {
         this.placeAboveChest();
         return;
      }
      BlockPos chest = this.findTargetChest();
      if (chest == null) {
         this.delayTimer.reset();
         return;
      }
      this.preparePlacement(chest);
   }

   private void placeAboveChest() {
      if (!((double)(this.pendingChest.getY() + 1) > minecraftClient.player.getY() + (double)minecraftClient.player.getEyeHeight(minecraftClient.player.getPose()))) {
         BlockHitResult hit = new BlockHitResult(Scaffold.getVec3(this.pendingChest, Direction.UP), Direction.UP, this.pendingChest, false);
         InteractionResult result = minecraftClient.gameMode.useItemOn(minecraftClient.player, this.placementSlot.hand(), hit);
         if (result == InteractionResult.SUCCESS) {
            minecraftClient.player.swing(this.placementSlot.hand());
         }
         if (this.placementSlot.hand() != InteractionHand.OFF_HAND) {
            minecraftClient.player.getInventory().setSelectedSlot(this.previousSlot);
         }
      }
      this.delayTimer.reset();
      this.updateDelay();
      minecraftClient.options.keyShift.setDown(this.previousSneakState);
      minecraftClient.player.setShiftKeyDown(this.previousSneakState);
      this.placingPending = false;
   }

   private void preparePlacement(BlockPos chest) {
      this.previousSlot = minecraftClient.player.getInventory().getSelectedSlot();
      this.placementSlot = null;
      this.placementSlot = this.findPlacementSlot();
      if (this.placementSlot == null || !this.placementSlot.hasBlockItem()) {
         return;
      }
      if (!((double)(chest.getY() + 1) < minecraftClient.player.getY() + (double)minecraftClient.player.getEyeHeight(minecraftClient.player.getPose()))) {
         return;
      }
      Vec3 aimPoint = this.findAimPoint(chest);
      if (aimPoint == null) {
         return;
      }
      Rotation rotation = RotationUtils.getPlayerRotationToPoint(aimPoint);
      BlockHitResult hit = this.raycastChest(rotation);
      if (hit == null || !hit.getBlockPos().equals(chest)) {
         return;
      }
      RotationUtils.rotationList.add(new Pair<>(rotation, 0));
      RotationUtils.strafeFixMode = Southside.INSTANCE.getModuleManager().getModuleByClass(StrafeFix.class).resolveMoveFixMode();
      if (this.placementSlot.hand() != InteractionHand.OFF_HAND) {
         minecraftClient.player.getInventory().setSelectedSlot(this.placementSlot.inventorySlot());
      }
      this.pendingChest = chest;
      this.placingPending = true;
      this.previousSneakState = minecraftClient.options.keyShift.isDown();
      minecraftClient.options.keyShift.setDown(true);
      minecraftClient.player.setShiftKeyDown(true);
   }

   private BlockPlacementSlot findPlacementSlot() {
      ItemStack offhand = minecraftClient.player.getOffhandItem();
      if (offhand.getItem() instanceof BlockItem && isPlaceableBlockItem(minecraftClient.player.getOffhandItem().getItem())) {
         return new BlockPlacementSlot(45, InteractionHand.OFF_HAND);
      }
      ItemStack mainHand = minecraftClient.player.getMainHandItem();
      if (mainHand.getItem() instanceof BlockItem && isPlaceableBlockItem(minecraftClient.player.getMainHandItem().getItem())) {
         return new BlockPlacementSlot(minecraftClient.player.getInventory().getSelectedSlot(), InteractionHand.MAIN_HAND);
      }
      BlockPlacementSlot selected = null;
      for (int slot = 0; slot < 9; slot++) {
         ItemStack stack = minecraftClient.player.getInventory().getItem(slot);
         if (stack.getItem() instanceof BlockItem && isPlaceableBlockItem(stack.getItem())) {
            selected = new BlockPlacementSlot(slot, InteractionHand.MAIN_HAND);
         }
      }
      return selected;
   }

   private Vec3 findAimPoint(BlockPos chest) {
      Vec3 nearestPoint = null;
      double nearestDistance = Double.MAX_VALUE;
      for (double x = 0.1; x <= 0.9; x += 0.1) {
         for (double z = 0.1; z <= 0.9; z += 0.1) {
            Vec3 point = new Vec3((double)chest.getX() + x, (double)(chest.getY() + 1), (double)chest.getZ() + z);
            double distance = minecraftClient.player.getEyePosition(1.0F).distanceToSqr(point);
            if (distance < nearestDistance) {
               nearestPoint = point;
               nearestDistance = distance;
            }
         }
      }
      return nearestPoint;
   }

   private BlockHitResult raycastChest(Rotation rotation) {
      Entity camera = RayCastUtils.client.getCameraEntity();
      if (camera == null) {
         return null;
      }
      Vec3 origin = RayCastUtils.client.player.getEyePosition(1.0F);
      Vec3 direction = RayCastUtils.getRotationVector(rotation.pitch, rotation.yaw);
      Vec3 end = origin.add(direction.x * 4.5, direction.y * 4.5, direction.z * 4.5);
      return RayCastUtils.client.level.clip(new ClipContext(origin, end, net.minecraft.world.level.ClipContext.Block.OUTLINE, Fluid.NONE, camera));
   }

   private BlockPos findTargetChest() {
      if (minecraftClient.player == null || minecraftClient.level == null) {
         return null;
      }
      BlockPos origin = minecraftClient.player.blockPosition();
      Vec3 playerPosition = minecraftClient.player.position();
      int radius = (int)Math.ceil(this.range.getValue().floatValue());
      BlockPos nearest = null;
      double nearestDistance = Double.MAX_VALUE;
      ChestTracker tracker = Southside.INSTANCE.getChestTracker();
      for (int x = -radius; x <= radius; x++) {
         for (int y = -radius; y <= radius; y++) {
            for (int z = -radius; z <= radius; z++) {
               BlockPos candidate = origin.offset(x, y, z);
               double distance = playerPosition.distanceTo(Vec3.atCenterOf(candidate));
               if (distance > this.range.getValue().floatValue()) {
                  continue;
               }
               if (this.blockAllOpened.getValue() ? !tracker.chestPositions.contains(candidate) : !tracker.openedChestHistory.contains(candidate)) {
                  continue;
               }
               if (this.observedOpenedChests.contains(candidate) && this.isContainerBlock(candidate)
                  && !hasSolidBlockAbove(candidate) && this.isSpaceEmptyAt(candidate.above()) && distance < nearestDistance) {
                  nearest = candidate;
                  nearestDistance = distance;
               }
            }
         }
      }
      return nearest;
   }

   private boolean isSpaceEmptyAt(BlockPos pos) {
      return minecraftClient.level != null && minecraftClient.level.noCollision(minecraftClient.player, new AABB(pos));
   }

   public static boolean hasSolidBlockAbove(BlockPos pos) {
      return minecraftClient.level != null && isPlaceableFullCube(minecraftClient.level.getBlockState(pos.above()).getBlock());
   }

   @EventHandler
   public void onPacket(PacketEvent event) {
      if (minecraftClient.level != null && event.getPacket() instanceof ClientboundBlockEventPacket packet) {
         BlockState state = minecraftClient.level.getBlockState(packet.getPos());
         if (state.getBlock() instanceof ChestBlock && packet.getB0() == 1 && packet.getB1() == 1) {
            this.observedOpenedChests.add(packet.getPos());
         }
      }
   }

   private boolean isContainerBlock(BlockPos pos) {
      if (minecraftClient.level == null) {
         return false;
      }
      BlockState state = minecraftClient.level.getBlockState(pos);
      return state.getBlock() instanceof ChestBlock || state.getBlock() instanceof EnderChestBlock || state.getBlock() instanceof ShulkerBoxBlock;
   }

   private static boolean isPlaceableFullCube(Block block) {
      return !BLACKLISTED_BLOCKS.contains(block) && SlotUtils.isFullCubeBlock(block);
   }

   private static boolean isPlaceableBlockItem(Item item) {
      return item instanceof BlockItem blockItem && !BLACKLISTED_BLOCKS.contains(blockItem.getBlock()) && SlotUtils.isGoodForBridging(item);
   }

   private void updateDelay() {
      int minimum = this.minDelay.getValue().intValue();
      int maximum = this.maxDelay.getValue().intValue();
      if (minimum > maximum) {
         this.nextDelay = minimum;
      } else {
         int bound = maximum - minimum + 1;
         int offset = bound <= 1 ? 0 : RandomUtils.random.nextInt(1, bound);
         this.nextDelay = (long)(minimum + offset);
      }
   }

   private record BlockPlacementSlot(int inventorySlot, InteractionHand hand) {
      private static boolean isSolidBottomFace(Block block) {
         BlockState state = block.defaultBlockState();
         VoxelShape shape = state.getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
         return Block.isFaceFull(shape, Direction.DOWN);
      }

      private boolean hasBlockItem() {
         if (this.hand == InteractionHand.OFF_HAND) {
            ItemStack offhand = minecraftClient.player.getOffhandItem();
            if (!offhand.isEmpty() && offhand.getItem() instanceof BlockItem) {
               return isSolidBottomFace(Block.byItem(offhand.getItem()));
            }
         }
         ItemStack stack = minecraftClient.player.getInventory().getItem(this.inventorySlot);
         return !stack.isEmpty() && stack.getItem() instanceof BlockItem && isSolidBottomFace(Block.byItem(stack.getItem()));
      }
   }
}
