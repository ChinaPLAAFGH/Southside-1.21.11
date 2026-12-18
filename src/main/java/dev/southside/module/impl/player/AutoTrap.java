package dev.southside.module.impl.player;

import cc.polyfrost.oneconfig.config.options.impl.Slider;
import dev.southside.Southside;
import dev.southside.event.events.RotationEvent;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.module.ModuleManager;
import dev.southside.module.impl.combat.KillAura;
import dev.southside.module.impl.world.Scaffold;
import dev.southside.orbit.EventHandler;
import dev.southside.utils.combat.TargetFilter;
import dev.southside.utils.math.RayBoxIntersection;
import dev.southside.utils.player.SmoothRotationUtil;
import dev.southside.utils.rotation.RotationUtils;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.WebBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public class AutoTrap extends Module {
   private static final List<Item> TRAP_ITEMS = List.of(Items.COBWEB, Items.LAVA_BUCKET);

   public final Slider range = new Slider("Range", 3.0, 3.0, 4.0, 0.01);
   public final Slider lavaRetrieve = new Slider("LavaRetrieve", 30, 2, 30, 1);

   private final Map<BlockPos, Integer> placedLavaTicks = new HashMap<>();

   public AutoTrap() {
      super(Category.Player, "AutoTrap", "我会trap别人。");
   }

   @Override
   public int rotationPriority() {
      return -2;
   }

   @EventHandler
   public void onRotation(RotationEvent event) {
      if (mc.player == null || mc.level == null || mc.gameMode == null) {
         return;
      }
      ModuleManager modules = Southside.INSTANCE.getModuleManager();
      if (modules.getModuleByClass(Scaffold.class).isEnabled() || modules.getModuleByClass(KillAura.class).isEnabled()) {
         return;
      }
      retrieveLava();
      Entity target = findTarget();
      if (target == null || !target.isAlive() || target.isRemoved() || mc.player.distanceTo(target) > range.getValue().doubleValue()) {
         return;
      }
      int trapSlot = findTrapSlot();
      if (trapSlot != -1) {
         placeTrap(target, trapSlot);
      }
   }

   private Entity findTarget() {
      List<Entity> candidates = new ArrayList<>();
      Vec3 eyePosition = mc.player.getEyePosition();
      for (Entity entity : mc.level.entitiesForRendering()) {
         if (TargetFilter.isValidTarget(entity)
            && RayBoxIntersection.clampToBox(eyePosition, entity.getBoundingBox()).distanceTo(eyePosition) <= range.getValue().doubleValue()
            && !entity.isInLava() && !(mc.level.getBlockState(entity.blockPosition()).getBlock() instanceof WebBlock)
            && mc.level.getBlockState(entity.blockPosition().below()).isSolid()) {
            candidates.add(entity);
         }
      }
      candidates.sort((first, second) -> (int)(first.distanceTo(mc.player) - second.distanceTo(mc.player)));
      return candidates.isEmpty() ? null : candidates.getFirst();
   }

   private int findTrapSlot() {
      for (int slot = 0; slot < 9; slot++) {
         if (TRAP_ITEMS.contains(mc.player.getInventory().getItem(slot).getItem())) {
            return slot;
         }
      }
      return -1;
   }

   private void placeTrap(Entity target, int slot) {
      int previousSlot = mc.player.getInventory().getSelectedSlot();
      mc.player.getInventory().setSelectedSlot(slot);
      try {
         BlockPos support = target.blockPosition().below();
         RotationUtils.setRotation(SmoothRotationUtil.rotationToFaceCenter(support, Direction.UP), rotationPriority());
         if (mc.player.getInventory().getItem(slot).getItem() == Items.COBWEB) {
            Vec3 hitPosition = new Vec3(support.getX() + 0.5, support.getY() + 1, support.getZ() + 0.5);
            BlockHitResult hit = new BlockHitResult(hitPosition, Direction.UP, support, false);
            mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, hit);
            mc.player.swing(InteractionHand.MAIN_HAND);
         } else {
            mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
            placedLavaTicks.put(support.above(), 0);
         }
      } finally {
         mc.player.getInventory().setSelectedSlot(previousSlot);
      }
   }

   private void retrieveLava() {
      if (placedLavaTicks.isEmpty()) {
         return;
      }
      List<BlockPos> ready = new ArrayList<>();
      placedLavaTicks.entrySet().removeIf(entry -> {
         BlockPos position = entry.getKey();
         if (!mc.level.getBlockState(position).is(Blocks.LAVA) || !mc.level.getFluidState(position).isSource()) {
            return true;
         }
         if (entry.getValue() >= lavaRetrieve.getValue().intValue()) {
            ready.add(position);
            return true;
         }
         entry.setValue(entry.getValue() + 1);
         return false;
      });
      if (ready.isEmpty()) {
         return;
      }
      int bucketSlot = findEmptyBucketSlot();
      if (bucketSlot == -1) {
         return;
      }
      int previousSlot = mc.player.getInventory().getSelectedSlot();
      mc.player.getInventory().setSelectedSlot(bucketSlot);
      try {
         RotationUtils.setRotation(SmoothRotationUtil.rotationToFaceCenter(ready.getFirst(), Direction.UP), 0);
         InteractionResult result = mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
         if (result.consumesAction()) {
            mc.player.swing(InteractionHand.MAIN_HAND);
         }
      } finally {
         mc.player.getInventory().setSelectedSlot(previousSlot);
      }
   }

   private int findEmptyBucketSlot() {
      for (int slot = 0; slot < 9; slot++) {
         if (mc.player.getInventory().getItem(slot).getItem() == Items.BUCKET) {
            return slot;
         }
      }
      return -1;
   }
}
