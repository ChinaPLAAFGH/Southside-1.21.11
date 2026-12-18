package dev.southside.module.impl.combat;

import cc.polyfrost.oneconfig.config.options.impl.Dropdown;
import cc.polyfrost.oneconfig.config.options.impl.Slider;
import cc.polyfrost.oneconfig.config.options.impl.Switch;
import dev.southside.orbit.EventHandler;
import dev.southside.event.Stage;
import dev.southside.event.events.TickEvent;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.utils.BlockBreaker;
import dev.southside.utils.misc.Pair;
import dev.southside.utils.combat.TargetFilter;
import dev.southside.utils.types.Rotation;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;
import dev.southside.utils.rotation.RotationUtils;

public class FeetCity extends Module {
   public final Slider range = new Slider("Range", 4.0, 2.5, 6.0, 0.1);
   public final Dropdown mode = new Dropdown("Mode", "Legit", "Legit", "ThroughWall");
   public final Switch autoTool = new Switch("Auto Tool", true);
   public final Switch swing = new Switch("Swing", true);
   public final Slider extraDelayMs = new Slider("Extra Delay (ms)", 0.0, 0.0, 500.0, 5.0);
   private int previousSlot = -1;
   private final BlockBreaker blockBreaker = new BlockBreaker();

   public FeetCity() {
      super(Category.Combat, "FeetCity", "挖掘敌人脚下的方块");
   }

   @Override
   public void onDisable() {
      this.stopBreaking();
      super.onDisable();
   }

   @EventHandler
   public void onTick(TickEvent event) {
      if (event.getState() == Stage.POST
         || Minecraft.getInstance() == null
         || Minecraft.getInstance().player == null
         || Minecraft.getInstance().level == null) {
         return;
      }
      this.blockBreaker.tickBreaking();
      FeetTarget target = this.findTarget();
      if (target == null) {
         this.stopBreaking();
         return;
      }
      if (!this.mode.options[this.mode.getValue()].equalsIgnoreCase("ThroughWall") && !this.canSeeBlock(target.blockPos())) {
         this.stopBreaking();
         return;
      }
      if (!this.isWithinRange(target.blockPos())) {
         this.stopBreaking();
         return;
      }
      this.breakTargetBlock(target.blockPos());
   }

   public FeetTarget findTarget() {
      if (minecraftClient.level == null || minecraftClient.player == null) {
         return null;
      }
      Player closestPlayer = null;
      BlockPos closestBlock = null;
      double closestDistanceSquared = Double.MAX_VALUE;
      for (Player candidate : minecraftClient.level.players()) {
         if (candidate == minecraftClient.player || candidate == null || !candidate.isAlive() || candidate.isSpectator()
            || !TargetFilter.isValidTarget(candidate)) {
            continue;
         }
         BlockPos feetBlock = this.getFeetBlock(candidate);
         if (feetBlock == null) {
            continue;
         }
         double distanceSquared = minecraftClient.player.position().distanceToSqr(Vec3.atCenterOf(feetBlock));
         double maxRange = this.range.getValue().doubleValue();
         if (!(distanceSquared > maxRange * maxRange) && (closestPlayer == null || distanceSquared < closestDistanceSquared)) {
            closestPlayer = candidate;
            closestBlock = feetBlock;
            closestDistanceSquared = distanceSquared;
         }
      }
      return closestPlayer != null && closestBlock != null ? new FeetTarget(closestPlayer, closestBlock) : null;
   }

   public BlockPos getFeetBlock(Player player) {
      if (minecraftClient.level == null) {
         return null;
      }
      BlockPos feetBlock = BlockPos.containing(player.getX(), player.getY() - 0.2, player.getZ());
      if (this.isBreakableBlock(feetBlock)) {
         return feetBlock;
      }
      BlockPos blockBelow = feetBlock.below();
      return this.isBreakableBlock(blockBelow) ? blockBelow : null;
   }

   public boolean isBreakableBlock(BlockPos pos) {
      if (minecraftClient.level == null) {
         return false;
      }
      BlockState state = minecraftClient.level.getBlockState(pos);
      return !state.isAir() && state.getDestroySpeed(minecraftClient.level, pos) >= 0.0F;
   }

   public boolean isWithinRange(BlockPos pos) {
      if (minecraftClient.player == null) {
         return false;
      }
      double distanceSquared = minecraftClient.player.position().distanceToSqr(Vec3.atCenterOf(pos));
      double maxRange = this.range.getValue().doubleValue();
      return distanceSquared <= maxRange * maxRange;
   }

   public boolean canSeeBlock(BlockPos pos) {
      if (minecraftClient.player == null || minecraftClient.level == null) {
         return false;
      }
      Vec3 eyePos = minecraftClient.player.getEyePosition();
      BlockHitResult hit = minecraftClient.level.clip(
         new ClipContext(eyePos, Vec3.atCenterOf(pos), Block.COLLIDER, Fluid.NONE, minecraftClient.player)
      );
      return hit.getType() == Type.MISS || hit.getType() == Type.BLOCK && hit.getBlockPos().equals(pos);
   }

   public Direction getHitSide(BlockPos pos) {
      if (minecraftClient.player == null) {
         return null;
      }
      if (minecraftClient.player.pick(5.0, minecraftClient.getDeltaTracker().getGameTimeDeltaPartialTick(false), false) instanceof BlockHitResult hit
         && hit.getBlockPos().equals(pos)) {
         return hit.getDirection();
      }
      Vec3 eyePos = minecraftClient.player.getEyePosition();
      Vec3 delta = Vec3.atCenterOf(pos).subtract(eyePos);
      return Direction.getApproximateNearest(delta.x, delta.y, delta.z).getOpposite();
   }

   public void breakTargetBlock(BlockPos pos) {
      if (minecraftClient.level == null || minecraftClient.gameMode == null || minecraftClient.player == null) {
         return;
      }
      BlockState state = minecraftClient.level.getBlockState(pos);
      if (state.isAir() || state.getDestroySpeed(minecraftClient.level, pos) < 0.0F) {
         this.stopBreaking();
         return;
      }
      this.switchToBestTool(state);
      Direction side = this.getHitSide(pos);
      if (side == null) {
         this.stopBreaking();
         return;
      }
      Rotation rotation = RotationUtils.getRotationByVector(
         RotationUtils.client.player.getEyePosition(), Vec3.atCenterOf(pos).add(Vec3.atLowerCornerOf(side.getUnitVec3i()).scale(0.5)), false
      );
      if (rotation != null) {
         RotationUtils.rotationList.add(new Pair<>(rotation, 1));
      }
      if (!this.blockBreaker.isBreakingAt(pos)) {
         this.blockBreaker.startBreaking(pos, side, this.extraDelayMs.getValue().longValue(), this::onBreakFinished);
      }
      if (this.swing.getValue() && minecraftClient.player.attackAnim <= 0.0F) {
         minecraftClient.player.swing(InteractionHand.MAIN_HAND);
      }
   }

   public void switchToBestTool(BlockState state) {
      if (!this.autoTool.getValue() || minecraftClient.player == null) {
         return;
      }
      int bestSlot = -1;
      float bestSpeed = 1.0F;
      for (int slot = 0; slot < 9; slot++) {
         ItemStack stack = minecraftClient.player.getInventory().getItem(slot);
         if (!stack.isEmpty()) {
            float speed = stack.getDestroySpeed(state);
            if (speed > bestSpeed) {
               bestSpeed = speed;
               bestSlot = slot;
            }
         }
      }
      if (bestSlot != -1 && minecraftClient.player.getInventory().getSelectedSlot() != bestSlot) {
         if (this.previousSlot == -1) {
            this.previousSlot = minecraftClient.player.getInventory().getSelectedSlot();
         }
         minecraftClient.player.getInventory().setSelectedSlot(bestSlot);
      }
   }

   private void stopBreaking() {
      this.blockBreaker.abortBreaking();
      this.restoreSlot();
   }

   public void onBreakFinished(BlockPos pos, BlockState state) {
      this.restoreSlot();
   }

   public void restoreSlot() {
      if (minecraftClient.player != null && this.previousSlot != -1) {
         minecraftClient.player.getInventory().setSelectedSlot(this.previousSlot);
         this.previousSlot = -1;
      }
   }

   public record FeetTarget(Player player, BlockPos blockPos) {
   }
}
