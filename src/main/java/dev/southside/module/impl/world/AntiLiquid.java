package dev.southside.module.impl.world;

import cc.polyfrost.oneconfig.config.options.impl.Slider;
import cc.polyfrost.oneconfig.config.options.impl.Switch;
import dev.southside.Southside;
import dev.southside.event.events.RotationAppliedEvent;
import dev.southside.event.events.RotationEvent;
import dev.southside.event.events.SetWorldEvent;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.module.impl.player.AutoBucket;
import dev.southside.orbit.EventHandler;
import dev.southside.utils.misc.Pair;
import dev.southside.utils.player.SlotUtils;
import dev.southside.utils.raytrace.ClientRayTraceUtil;
import dev.southside.utils.rotation.RotationUtils;
import dev.southside.utils.types.Rotation;
import java.util.HashMap;
import java.util.Map.Entry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import java.util.Map;

public class AntiLiquid extends Module {
   private static final int SOURCE_COOLDOWN_TICKS = 15;
   private static final Direction[] SUPPORT_DIRECTIONS = {
      Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST, Direction.UP
   };
   public final Slider range = new Slider("Range", 4.0, 3.0, 5.0, 0.5);
   public final Switch water = new Switch("Water", true);
   public final Switch lava = new Switch("Lava", true);
   private final Map<BlockPos, Integer> cooldowns = new HashMap<>();
   private PlacementState state = PlacementState.SCAN;
   private BlockPos liquidSource;
   private BlockPos supportBlock;
   private Direction supportFace;
   private int delayTicks;
   private int previousSlot = -1;
   private boolean placePending;

   public AntiLiquid() {
      super(Category.World, "AntiLiquid", "Automatically places blocks on liquid sources in view.");
   }

   @Override
   public int rotationPriority() {
      return 2;
   }

   @Override
   public void onEnable() {
      this.cooldowns.clear();
      this.resetPlacementState();
   }

   @Override
   public void onDisable() {
      if (this.previousSlot != -1 && minecraftClient.player != null) {
         minecraftClient.player.getInventory().setSelectedSlot(this.previousSlot);
      }
      this.resetPlacementState();
   }

   @EventHandler
   public void onSetWorld(SetWorldEvent event) {
      this.cooldowns.clear();
      this.resetPlacementState();
   }

   @Override
   public void reset() {
      this.resetPlacementState();
   }

   private void resetPlacementState() {
      this.state = PlacementState.SCAN;
      this.liquidSource = null;
      this.supportBlock = null;
      this.supportFace = null;
      this.delayTicks = 0;
      this.previousSlot = -1;
      this.placePending = false;
   }

   @EventHandler
   public void onUpdate(RotationEvent event) {
      if (minecraftClient.player == null || minecraftClient.level == null || minecraftClient.gameMode == null) {
         return;
      }
      switch (this.state) {
         case SCAN -> this.scanForLiquidSources();
         case DELAY -> {
            if (--this.delayTicks <= 0) {
               this.state = PlacementState.ROTATE;
            }
         }
         case ROTATE -> this.preparePlacementRotation();
         case PLACE -> { }
         case RESTORE -> {
            if (this.previousSlot != -1) {
               minecraftClient.player.getInventory().setSelectedSlot(this.previousSlot);
               this.previousSlot = -1;
            }
            this.state = PlacementState.SCAN;
         }
      }
   }

   private int findPlaceableHotbarSlot() {
      for (int slot = 0; slot < 9; slot++) {
         ItemStack stack = minecraftClient.player.getInventory().getItem(slot);
         if (!stack.isEmpty() && stack.getItem() instanceof BlockItem && SlotUtils.isGoodForBridging(stack.getItem())) {
            return slot;
         }
      }
      return -1;
   }

   private boolean findAdjacentSupport(BlockPos source) {
      for (Direction direction : SUPPORT_DIRECTIONS) {
         BlockPos neighbor = source.relative(direction);
         BlockState blockState = minecraftClient.level.getBlockState(neighbor);
         if (!blockState.isAir() && !blockState.liquid() && !blockState.canBeReplaced()) {
            this.supportBlock = neighbor;
            this.supportFace = direction.getOpposite();
            return true;
         }
      }
      return false;
   }

   private void preparePlacementRotation() {
      if (this.liquidSource == null || this.supportBlock == null) {
         this.state = PlacementState.SCAN;
         return;
      }
      int slot = this.findPlaceableHotbarSlot();
      if (slot == -1) {
         this.state = PlacementState.SCAN;
         return;
      }
      Rotation rotation = RotationUtils.getRotationToFace(this.supportBlock, this.supportFace);
      if (rotation == null) {
         this.cooldowns.put(this.liquidSource, SOURCE_COOLDOWN_TICKS);
         this.state = PlacementState.SCAN;
         return;
      }
      this.previousSlot = minecraftClient.player.getInventory().getSelectedSlot();
      minecraftClient.player.getInventory().setSelectedSlot(slot);
      RotationUtils.rotationList.add(new Pair<>(rotation, this.rotationPriority()));
      this.placePending = true;
      this.state = PlacementState.PLACE;
   }

   @EventHandler
   public void onPreInputTick(RotationAppliedEvent event) {
      if (minecraftClient.player == null || minecraftClient.level == null || minecraftClient.gameMode == null
         || this.state != PlacementState.PLACE || !this.placePending) {
         return;
      }
      this.placePending = false;
      this.updateRaycastOrigin();
      Rotation rotation = RotationUtils.getRotation();
      if (rotation == null) {
         this.state = PlacementState.RESTORE;
         return;
      }
      if (!ClientRayTraceUtil.didHitBlockFace(rotation, this.supportBlock, this.supportFace, false, ClientRayTraceUtil::isIgnoredBlock)) {
         this.finishPlacementAttempt();
         return;
      }
      BlockHitResult hit = ClientRayTraceUtil.getFacedBlock(rotation.yaw, rotation.pitch, ClientRayTraceUtil::isIgnoredBlock);
      if (hit == null) {
         this.finishPlacementAttempt();
         return;
      }
      InteractionResult result = minecraftClient.gameMode.useItemOn(minecraftClient.player, InteractionHand.MAIN_HAND, hit);
      if (result.consumesAction()) {
         minecraftClient.player.swing(InteractionHand.MAIN_HAND);
      }
      this.finishPlacementAttempt();
   }

   private void finishPlacementAttempt() {
      this.cooldowns.put(this.liquidSource, SOURCE_COOLDOWN_TICKS);
      this.state = PlacementState.RESTORE;
   }

   private static boolean tickCooldown(Entry<BlockPos, Integer> entry) {
      int previousTicks = entry.setValue(entry.getValue() - 1);
      return previousTicks <= 0;
   }

   private void updateRaycastOrigin() {
      if (net.minecraft.client.Minecraft.getInstance().player != null) {
         ClientRayTraceUtil.eyePos = net.minecraft.client.Minecraft.getInstance().player.getEyePosition();
      }
   }

   private void scanForLiquidSources() {
      this.cooldowns.entrySet().removeIf(AntiLiquid::tickCooldown);
      this.updateRaycastOrigin();
      BlockPos origin = minecraftClient.player.blockPosition();
      int radius = (int)Math.ceil(this.range.getValue().floatValue());
      Vec3 eyePosition = minecraftClient.player.getEyePosition();
      for (int x = -radius; x <= radius; x++) {
         for (int y = -radius; y <= radius; y++) {
            for (int z = -radius; z <= radius; z++) {
               BlockPos candidate = origin.offset(x, y, z);
               if (this.cooldowns.containsKey(candidate) || eyePosition.distanceTo(Vec3.atCenterOf(candidate)) > this.range.getValue().floatValue()) {
                  continue;
               }
               FluidState fluid = minecraftClient.level.getFluidState(candidate);
               if (!fluid.isSource()) {
                  continue;
               }
               boolean isWater = minecraftClient.level.getBlockState(candidate).getBlock() == Blocks.WATER;
               boolean isLava = minecraftClient.level.getBlockState(candidate).getBlock() == Blocks.LAVA;
               if ((!isWater || this.water.getValue()) && (!isLava || this.lava.getValue()) && (isWater || isLava)
                  && (!isWater || !this.isAutoBucketHandlingWater()) && !this.hasAdjacentSource(candidate)
                  && this.isBlockVisibleAlongRay(candidate, eyePosition) && this.findAdjacentSupport(candidate)) {
                  this.liquidSource = candidate;
                  this.delayTicks = 1;
                  this.state = PlacementState.DELAY;
                  return;
               }
            }
         }
      }
   }

   private boolean hasAdjacentSource(BlockPos pos) {
      for (Direction direction : Direction.values()) {
         if (direction != Direction.UP && direction != Direction.DOWN && minecraftClient.level.getFluidState(pos.relative(direction)).isSource()) {
            return true;
         }
      }
      return false;
   }

   private boolean isAutoBucketHandlingWater() {
      AutoBucket autoBucket = Southside.INSTANCE.getModuleManager().getModuleByClass(AutoBucket.class);
      return autoBucket.isEnabled() && autoBucket.hasPendingAction();
   }

   private boolean isBlockVisibleAlongRay(BlockPos pos, Vec3 eyePosition) {
      Vec3 center = Vec3.atCenterOf(pos);
      Rotation rotation = RotationUtils.getPlayerRotationToPoint(center);
      double targetDistance = eyePosition.distanceToSqr(center);
      BlockHitResult hit = ClientRayTraceUtil.getFacedBlock(rotation.yaw, rotation.pitch, ClientRayTraceUtil::isIgnoredBlock);
      return hit == null || eyePosition.distanceToSqr(hit.getLocation()) >= targetDistance;
   }

   private enum PlacementState {
      SCAN, DELAY, ROTATE, PLACE, RESTORE
   }
}
