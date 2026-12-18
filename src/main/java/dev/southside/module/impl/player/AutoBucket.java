package dev.southside.module.impl.player;

import cc.polyfrost.oneconfig.config.options.impl.Slider;
import cc.polyfrost.oneconfig.config.options.impl.Switch;
import dev.southside.Southside;
import dev.southside.event.events.ItemUseEvent;
import dev.southside.event.events.RotationAppliedEvent;
import dev.southside.event.events.RotationEvent;
import dev.southside.manager.PacketOrderManager;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.module.impl.combat.KillAura;
import dev.southside.module.impl.combat.Velocity;
import dev.southside.module.impl.movement.LongJump;
import dev.southside.orbit.EventHandler;
import dev.southside.utils.player.InventoryItemSearch;
import dev.southside.utils.player.PlayerUtils;
import dev.southside.utils.raytrace.ClientRayTraceUtil;
import dev.southside.utils.rotation.Priority;
import dev.southside.utils.rotation.RotationUtils;
import dev.southside.utils.types.Rotation;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.level.block.AirBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.TallGrassBlock;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public class AutoBucket extends Module {
   public final Switch antiPause = new Switch("AntiPause", true);
   public final Slider minDistance = new Slider("MinDistance", 3, 3, 10);
   public final Switch autoMLG = new Switch("AutoMLG", false);
   public final Switch antiFire = new Switch("AntiFire", false);
   public final Switch macePriority = new Switch("Mace Priority", true);
   public final Switch fireballCooldown = new Switch("Fireball Cooldown", true);

   private int fireballCooldownTicks;
   private boolean rotationPending;
   private boolean collectWaterPending;
   private int previousSlot = -1;
   private int pendingActionTicks;

   public AutoBucket() {
      super(Category.Player, "AutoBucket", "我会落地水，");
   }

   @Override
   public int getRotationPriorityOffset() {
      return 495;
   }

   @Override
   public int rotationPriority() {
      if (macePriority.getValue() && mc.player != null && mc.player.getMainHandItem().getItem() instanceof MaceItem
         && MaceItem.canSmashAttack(mc.player)) {
         return Southside.INSTANCE.getModuleManager().getModuleByClass(KillAura.class).rotationPriority() - 1;
      }
      return Priority.Higher + getRotationPriorityOffset();
   }

   public boolean hasPendingAction() {
      return rotationPending || collectWaterPending;
   }

   public boolean updatePendingAction() {
      if (!hasPendingAction()) {
         pendingActionTicks = 0;
         return false;
      }
      if (++pendingActionTicks <= 20) {
         return true;
      }
      collectWaterPending = false;
      rotationPending = false;
      pendingActionTicks = 0;
      restoreSlot();
      return false;
   }

   @EventHandler(priority = -200)
   public void onItemUse(ItemUseEvent event) {
      if (fireballCooldown.getValue() && !event.isCancelled() && mc.player != null
         && (mc.player.getOffhandItem().is(Items.FIRE_CHARGE) || mc.player.getMainHandItem().is(Items.FIRE_CHARGE))) {
         fireballCooldownTicks = 10;
      }
   }

   @EventHandler
   public void onRotationApplied(RotationAppliedEvent event) {
      Rotation rotation = RotationUtils.getRotation();
      if (rotation == null || !rotationPending || mc.player == null || mc.gameMode == null) {
         return;
      }
      BlockHitResult hit = ClientRayTraceUtil.getFacedBlock(rotation.yaw, rotation.pitch, AutoBucket::isIgnoredBlock);
      if (hit != null) {
         rotationPending = false;
         mc.hitResult = hit;
         InteractionResult result = mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
         PacketOrderManager.rightClicking = true;
         if (result.consumesAction()) {
            mc.player.swing(InteractionHand.MAIN_HAND);
         }
      }
      if (mc.player.getInventory().getItem(mc.player.getInventory().getSelectedSlot()).is(Items.BUCKET)) {
         collectWaterPending = true;
      }
      restoreSlot();
   }

   @EventHandler
   public void onRotation(RotationEvent event) {
      if (mc.player == null || mc.level == null || PlayerUtils.setbackTickCounter < 3) {
         return;
      }
      if (fireballCooldownTicks > 0) {
         fireballCooldownTicks--;
      }
      if (mc.player.isCreative() || Southside.INSTANCE.getModuleManager().getModuleByClass(LongJump.class).isEnabled()
         || mc.player.isUsingItem() || mc.screen != null) {
         return;
      }

      List<LandingTarget> targets = needsFallProtection() ? findLandingTargets() : List.of();
      boolean extinguishFire = shouldExtinguishFire();
      if (!targets.isEmpty() || extinguishFire) {
         int waterSlot = InventoryItemSearch.findSlotWithItem(0, 9, Items.WATER_BUCKET);
         if (waterSlot != -1) {
            if (targets.isEmpty()) {
               targets = findLandingTargets();
            }
            if (targets.isEmpty()) {
               return;
            }
            LandingTarget target = selectLandingTarget(targets);
            previousSlot = mc.player.getInventory().getSelectedSlot();
            aimBucketAt(waterSlot, target.position);
            collectWaterPending = true;
            return;
         }
      }
      collectPlacedWater();
   }

   private boolean needsFallProtection() {
      if (!autoMLG.getValue()) {
         return false;
      }
      float minimumFall = minDistance.getValue().floatValue();
      if (mc.player.hasEffect(MobEffects.JUMP_BOOST)) {
         MobEffectInstance jumpBoost = mc.player.getEffect(MobEffects.JUMP_BOOST);
         if (jumpBoost != null) {
            minimumFall += jumpBoost.getAmplifier() + 1;
         }
      }
      return mc.player.fallDistance > minimumFall && !mc.player.isInWater();
   }

   private boolean shouldExtinguishFire() {
      return antiFire.getValue() && mc.player.isOnFire() && !mc.player.hasEffect(MobEffects.FIRE_RESISTANCE)
         && !mc.player.isInWater() && !shouldPauseForCombat() && fireballCooldownTicks <= 0;
   }

   private boolean shouldPauseForCombat() {
      if (!antiPause.getValue()) {
         return false;
      }
      var modules = Southside.INSTANCE.getModuleManager();
      boolean targetInRange = KillAura.target != null
         && (double)mc.player.distanceTo(KillAura.target) <= modules.getModuleByClass(KillAura.class).range.getDouble();
      boolean velocityHeld = modules.getModuleByClass(Velocity.class).isEnabled() && Velocity.velocityHeld;
      return targetInRange || velocityHeld;
   }

   private static List<LandingTarget> findLandingTargets() {
      List<LandingTarget> targets = new ArrayList<>();
      Vec3 velocity = mc.player.getDeltaMovement();
      int rangeX = (int)Math.ceil(velocity.x * velocity.x);
      int rangeY = (int)Math.ceil(velocity.y * velocity.y);
      int rangeZ = (int)Math.ceil(velocity.z * velocity.z);
      BlockPos playerPosition = mc.player.blockPosition();
      AABB playerBounds = mc.player.getBoundingBox();
      for (int x = -rangeX; x <= rangeX; x++) {
         for (int z = -rangeZ; z <= rangeZ; z++) {
            for (int depth = 0; depth <= rangeY; depth++) {
               BlockPos position = playerPosition.offset(x, 0, z).below(depth);
               BlockState state = mc.level.getBlockState(position);
               AABB bounds = new AABB(position).setMaxY(position.getY() + 3);
               if (bounds.intersects(playerBounds) && !state.isAir()) {
                  targets.add(new LandingTarget(position, bounds));
               }
            }
         }
      }
      return targets;
   }

   private static LandingTarget selectLandingTarget(List<LandingTarget> targets) {
      targets.sort(Comparator.comparingInt(target -> target.position.getY()));
      Collections.reverse(targets);
      int highestY = targets.getFirst().position.getY();
      targets.removeIf(target -> target.position.getY() != highestY);
      AABB playerBounds = mc.player.getBoundingBox();
      Vec3 feet = playerBounds.getCenter().with(Axis.Y, playerBounds.minY);
      targets.sort(Comparator.comparingDouble(target -> Vec3.atLowerCornerOf(target.position).distanceToSqr(feet)));
      targets.sort(Comparator.comparing(target -> !target.bounds.contains(mc.player.position())));
      return targets.getFirst();
   }

   private void collectPlacedWater() {
      int bucketSlot = InventoryItemSearch.findSlotWithItem(0, 9, Items.BUCKET);
      if (bucketSlot == -1 || !collectWaterPending) {
         return;
      }
      previousSlot = mc.player.getInventory().getSelectedSlot();
      int range = (int)Math.ceil(mc.player.blockInteractionRange());
      BlockPos origin = mc.player.blockPosition();
      List<BlockPos> sources = new ArrayList<>();
      for (int x = -range; x <= range; x++) {
         for (int y = -range; y <= range; y++) {
            for (int z = -range; z <= range; z++) {
               BlockPos position = origin.offset(x, y, z);
               FluidState fluid = mc.player.level().getFluidState(position);
               if (fluid.isSource() && fluid.getType() == Fluids.WATER) {
                  sources.add(position);
               }
            }
         }
      }
      sources.removeIf(AutoBucket::isSourceObstructed);
      if (!sources.isEmpty()) {
         aimBucketAt(bucketSlot, sources.getFirst());
         collectWaterPending = false;
      }
   }

   private void aimBucketAt(int slot, BlockPos target) {
      Rotation rotation = rotationToTop(target);
      mc.player.getInventory().setSelectedSlot(slot);
      RotationUtils.setRotation(rotation, rotationPriority());
      rotationPending = true;
   }

   private static Rotation rotationToTop(BlockPos position) {
      Vec3 offset = RotationUtils.getRandomPointOnBlockFace(position, Direction.UP).subtract(mc.player.getEyePosition());
      float yaw = (float)Math.toDegrees(Math.atan2(offset.z, offset.x)) - 90.0F;
      float pitch = (float)Math.toDegrees(-Math.atan2(offset.y, Math.sqrt(offset.x * offset.x + offset.z * offset.z)));
      return new Rotation(yaw, pitch);
   }

   private static boolean isSourceObstructed(BlockPos position) {
      Rotation rotation = rotationToTop(position);
      BlockHitResult hit = ClientRayTraceUtil.getFacedBlock(rotation.yaw, rotation.pitch, AutoBucket::isIgnoredBlock);
      return hit == null || !position.equals(hit.getBlockPos());
   }

   private static boolean isIgnoredBlock(BlockState state) {
      Block block = state.getBlock();
      if (block instanceof LiquidBlock) {
         return false;
      }
      return block instanceof VegetationBlock || block instanceof SnowLayerBlock || block instanceof AirBlock || block instanceof TallGrassBlock;
   }

   private void restoreSlot() {
      if (previousSlot != -1 && mc.player != null) {
         mc.player.getInventory().setSelectedSlot(previousSlot);
         previousSlot = -1;
      }
   }

   private record LandingTarget(BlockPos position, AABB bounds) {}
}

