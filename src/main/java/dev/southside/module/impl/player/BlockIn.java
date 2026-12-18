package dev.southside.module.impl.player;

import cc.polyfrost.oneconfig.config.options.impl.Slider;
import cc.polyfrost.oneconfig.config.options.impl.Switch;
import dev.southside.Southside;
import dev.southside.event.events.MovementInputEvent;
import dev.southside.event.events.RotationAppliedEvent;
import dev.southside.event.events.RotationEvent;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.module.impl.movement.StrafeFix;
import dev.southside.orbit.EventHandler;
import dev.southside.utils.TimerUtil;
import dev.southside.utils.raytrace.ClientRayTraceUtil;
import dev.southside.utils.rotation.MoveFixMode;
import dev.southside.utils.rotation.RotationUtils;
import dev.southside.utils.types.Rotation;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public class BlockIn extends Module {
   private static final double CENTER_TOLERANCE = 0.15;
   private static final int MAX_PLACEMENT_ATTEMPTS = 6;
   private static final List<Direction> HORIZONTAL_DIRECTIONS =
      List.of(Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST);
   private static final List<Direction> SUPPORT_FACES =
      List.of(Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST);

   public final Slider delay = new Slider("Delay", 50.0, 0.0, 500.0, 10.0);
   public final Switch autoCenter = new Switch("AutoCenter", false);

   private final TimerUtil placeTimer = new TimerUtil();
   private final List<BlockPos> wallPositions = new ArrayList<>();
   private State state = State.DONE;
   private BlockPos origin;
   private BlockPos roofPosition;
   private Direction roofSupportDirection;
   private Placement placement;
   private int placementAttempts;
   private boolean jumpStarted;
   private boolean jumpKeyHeld;
   private boolean roofAlreadyPresent;

   public BlockIn() {
      super(Category.Player, "BlockIn");
   }

   @Override
   public void onEnable() {
      super.onEnable();
      if (mc.player == null) {
         return;
      }
      origin = mc.player.blockPosition();
      roofPosition = origin.above(2);
      buildWallPositions();
      roofSupportDirection = null;
      placement = null;
      placementAttempts = 0;
      jumpStarted = false;
      placeTimer.reset();
      roofAlreadyPresent = mc.level != null && !isReplaceable(roofPosition);
      state = autoCenter.getValue() ? State.CENTER : State.BUILD_WALLS;
   }

   @Override
   public void onDisable() {
      super.onDisable();
      state = State.DONE;
      origin = null;
      roofPosition = null;
      roofSupportDirection = null;
      wallPositions.clear();
      placement = null;
      placementAttempts = 0;
      jumpStarted = false;
      releaseJumpKey();
      roofAlreadyPresent = false;
      placeTimer.reset();
   }

   @EventHandler
   public void onRotation(RotationEvent event) {
      if (mc.player == null || mc.level == null || mc.screen != null || state == State.DONE) {
         return;
      }
      if (origin == null) {
         origin = mc.player.blockPosition();
         roofPosition = origin.above(2);
      }
      switch (state) {
         case CENTER -> moveToCenter();
         case BUILD_WALLS -> buildWalls();
         case JUMP -> startJump();
         case RAISE_SUPPORT -> raiseRoofSupport();
         case PLACE_ROOF -> placeRoof();
         case DONE -> { }
      }
   }

   private void buildWallPositions() {
      wallPositions.clear();
      Direction facing = mc.player.getDirection();
      for (int height = 0; height < 2; height++) {
         wallPositions.add(origin.relative(facing).above(height));
         for (Direction direction : HORIZONTAL_DIRECTIONS) {
            if (direction != facing) {
               wallPositions.add(origin.relative(direction).above(height));
            }
         }
      }
   }

   private double distanceToCenter() {
      double offsetX = origin.getX() + 0.5 - mc.player.getX();
      double offsetZ = origin.getZ() + 0.5 - mc.player.getZ();
      return Math.sqrt(offsetX * offsetX + offsetZ * offsetZ);
   }

   private void moveToCenter() {
      if (distanceToCenter() <= CENTER_TOLERANCE) {
         changeState(State.BUILD_WALLS);
         return;
      }
      Vec3 eyePosition = mc.player.getEyePosition();
      double offsetX = origin.getX() + 0.5 - eyePosition.x;
      double offsetZ = origin.getZ() + 0.5 - eyePosition.z;
      float yaw = (float)(Math.atan2(offsetZ, offsetX) * 180.0 / Math.PI) - 90.0F;
      RotationUtils.setRotation(new Rotation(yaw, 0.0F), 0, MoveFixMode.Strict);
   }

   @EventHandler
   public void onMovementInput(MovementInputEvent event) {
      if (mc.player == null || state != State.CENTER) {
         return;
      }
      event.setForward(false);
      event.setBackward(false);
      event.setLeft(false);
      event.setRight(false);
      event.setJump(false);
      event.setSneak(false);
      event.setSprint(false);
      if (distanceToCenter() > CENTER_TOLERANCE) {
         event.setForward(true);
      }
   }

   private void buildWalls() {
      if (!canPreparePlacement()) {
         return;
      }
      while (!wallPositions.isEmpty()) {
         BlockPos target = wallPositions.getFirst();
         Placement nextPlacement = isReplaceable(target) ? findPlacement(target, null, null) : null;
         if (nextPlacement != null) {
            beginPlacement(nextPlacement);
            return;
         }
         wallPositions.removeFirst();
      }
      changeState(roofAlreadyPresent ? State.DONE : State.JUMP);
   }

   private void startJump() {
      if (!jumpStarted && mc.player.onGround()) {
         mc.options.keyJump.setDown(true);
         jumpStarted = true;
         jumpKeyHeld = true;
         placeTimer.reset();
         return;
      }
      if (jumpKeyHeld && (!mc.player.onGround() || placeTimer.hasPassed(150L))) {
         releaseJumpKey();
      }
      if (jumpStarted && !mc.player.onGround()) {
         changeState(State.RAISE_SUPPORT);
      }
   }

   private void releaseJumpKey() {
      if (jumpKeyHeld) {
         mc.options.keyJump.setDown(false);
         jumpKeyHeld = false;
      }
   }

   private void raiseRoofSupport() {
      if (!canPreparePlacement() || !selectRoofSupportDirection()) {
         return;
      }
      BlockPos target = origin.relative(roofSupportDirection).above(2);
      if (!isReplaceable(target)) {
         changeState(State.PLACE_ROOF);
         return;
      }
      Placement nextPlacement = findPlacement(target, origin.relative(roofSupportDirection).above(), Direction.UP);
      if (nextPlacement == null) {
         changeState(State.PLACE_ROOF);
      } else {
         beginPlacement(nextPlacement);
      }
   }

   private void placeRoof() {
      if (roofPosition == null) {
         roofPosition = origin.above(2);
      }
      if (!isReplaceable(roofPosition)) {
         finish();
         return;
      }
      if (!mc.player.onGround() || !jumpStarted || !canPreparePlacement() || !selectRoofSupportDirection()) {
         return;
      }
      Placement nextPlacement = findPlacement(
         roofPosition, origin.relative(roofSupportDirection).above(2), roofSupportDirection.getOpposite());
      if (nextPlacement == null) {
         finish();
      } else {
         beginPlacement(nextPlacement);
      }
   }

   private boolean canPreparePlacement() {
      if (findBlockSlot() == -1) {
         finish();
         return false;
      }
      if (placement != null) {
         aimAtPlacement();
         return false;
      }
      return placeTimer.hasPassed(delay.getValue().longValue());
   }

   private boolean selectRoofSupportDirection() {
      if (roofSupportDirection == null) {
         roofSupportDirection = findBestWallDirection();
      }
      if (roofSupportDirection == null) {
         finish();
         return false;
      }
      return true;
   }

   private Direction findBestWallDirection() {
      Direction facing = mc.player.getDirection();
      for (int wallHeight = 2; wallHeight >= 1; wallHeight--) {
         if (hasWall(facing, wallHeight)) {
            return facing;
         }
         for (Direction direction : HORIZONTAL_DIRECTIONS) {
            if (direction != facing && hasWall(direction, wallHeight)) {
               return direction;
            }
         }
      }
      return facing;
   }

   private boolean hasWall(Direction direction, int height) {
      BlockPos position = origin.relative(direction);
      return !mc.level.getBlockState(position).isAir()
         && (height == 1 || !mc.level.getBlockState(position.above()).isAir());
   }

   private Placement findPlacement(BlockPos target, BlockPos preferredSupport, Direction preferredFace) {
      if (!isReplaceable(target)) {
         return null;
      }
      if (preferredSupport != null && preferredFace != null && isSolidSupport(preferredSupport)) {
         return new Placement(target, preferredSupport, preferredFace, RotationUtils.getRotationToFace(preferredSupport, preferredFace));
      }
      for (Direction face : SUPPORT_FACES) {
         BlockPos support = target.relative(face.getOpposite());
         if (isSolidSupport(support)) {
            return new Placement(target, support, face, RotationUtils.getRotationToFace(support, face));
         }
      }
      return null;
   }

   private void beginPlacement(Placement nextPlacement) {
      placement = nextPlacement;
      placementAttempts = 0;
      aimAtPlacement();
   }

   private void aimAtPlacement() {
      MoveFixMode moveFix = Southside.INSTANCE.getModuleManager().getModuleByClass(StrafeFix.class).resolveMoveFixMode();
      RotationUtils.setRotation(placement.rotation, 0, moveFix);
   }

   @EventHandler
   public void onRotationApplied(RotationAppliedEvent event) {
      if (placement == null || mc.player == null || mc.level == null || mc.gameMode == null) {
         return;
      }
      int blockSlot = findBlockSlot();
      if (blockSlot == -1) {
         finish();
         return;
      }
      Rotation rotation = RotationUtils.getRotation();
      if (rotation == null) {
         return;
      }
      ClientRayTraceUtil.eyePos = mc.player.getEyePosition();
      BlockHitResult hit = ClientRayTraceUtil.getFacedBlock(rotation.yaw, rotation.pitch, ClientRayTraceUtil::isIgnoredBlock);
      if (hit == null || !placement.support.equals(hit.getBlockPos()) || placement.face != hit.getDirection()) {
         retryPlacement();
         return;
      }
      int previousSlot = mc.player.getInventory().getSelectedSlot();
      BlockPos target = placement.target;
      boolean accepted;
      mc.player.getInventory().setSelectedSlot(blockSlot);
      try {
         accepted = mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, hit).consumesAction();
         if (accepted) {
            mc.player.swing(InteractionHand.MAIN_HAND);
         }
      } finally {
         mc.player.getInventory().setSelectedSlot(previousSlot);
      }
      if (accepted) {
         finishPlacementAttempt(target);
      } else {
         retryPlacement();
      }
   }

   private void retryPlacement() {
      if (++placementAttempts >= MAX_PLACEMENT_ATTEMPTS) {
         finishPlacementAttempt(placement.target);
      }
   }

   private void finishPlacementAttempt(BlockPos target) {
      placement = null;
      placementAttempts = 0;
      placeTimer.reset();
      switch (state) {
         case BUILD_WALLS -> {
            wallPositions.remove(target);
            if (wallPositions.isEmpty()) {
               changeState(roofAlreadyPresent ? State.DONE : State.JUMP);
            }
         }
         case RAISE_SUPPORT -> changeState(State.PLACE_ROOF);
         case PLACE_ROOF -> finish();
         default -> { }
      }
   }

   private void changeState(State nextState) {
      placement = null;
      placementAttempts = 0;
      placeTimer.reset();
      if (nextState == State.DONE) {
         finish();
      } else {
         state = nextState;
      }
   }

   private void finish() {
      setEnabled(false);
   }

   private int findBlockSlot() {
      for (int slot = 0; slot < 9; slot++) {
         if (isBuildingMaterial(mc.player.getInventory().getItem(slot))) {
            return slot;
         }
      }
      return -1;
   }

   private static boolean isBuildingMaterial(ItemStack stack) {
      if (stack.isEmpty() || !(stack.getItem() instanceof BlockItem blockItem)) {
         return false;
      }
      Block block = blockItem.getBlock();
      return block != Blocks.TNT && block != Blocks.SAND && block != Blocks.GRAVEL
         && block != Blocks.WATER && block != Blocks.LAVA
         && !block.toString().toLowerCase(Locale.ROOT).contains("door");
   }

   private boolean isReplaceable(BlockPos position) {
      BlockState block = mc.level.getBlockState(position);
      return block.isAir() || block.is(Blocks.WATER) || block.is(Blocks.LAVA);
   }

   private boolean isSolidSupport(BlockPos position) {
      BlockState block = mc.level.getBlockState(position);
      return !block.isAir() && !block.is(Blocks.WATER) && !block.is(Blocks.LAVA);
   }

   private record Placement(BlockPos target, BlockPos support, Direction face, Rotation rotation) {
   }

   private enum State {
      CENTER, BUILD_WALLS, JUMP, RAISE_SUPPORT, PLACE_ROOF, DONE
   }
}
