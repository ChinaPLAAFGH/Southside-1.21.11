package dev.southside.utils.player;

import dev.southside.Southside;
import dev.southside.mixininterfaces.MutableVec3d;
import dev.southside.event.Stage;
import dev.southside.orbit.EventHandler;
import dev.southside.event.PacketDirection;
import dev.southside.event.events.TickEvent;
import dev.southside.event.events.PacketEvent;
import dev.southside.event.events.SprintPacketEvent;
import dev.southside.utils.MinecraftInstance;
import dev.southside.utils.types.Rotation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.block.AirBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;

public class PlayerUtils implements MinecraftInstance {
   public static int jumpCooldownTicks = 0;
   public static int offGroundTicks = 0;
   public static int onGroundTicks = 0;
   public static int lastGroundTicks = 0;
   public static int setbackTickCounter = 0;
   public static int sprintTickCounter = 0;
   public static double lastPitchDiff = Double.MIN_VALUE;
   public static double lastPlacePitchDiff = Double.MIN_VALUE;
   public static boolean sprinting = false;
   public static Vec3 lastPlayerVelocity = new Vec3(0.0, 0.0, 0.0);
   public static boolean autoJumpEnabled = false;

   public static boolean isMoving() {
      return client.player != null && (client.player.xxa != 0.0F || client.player.zza != 0.0F);
   }

   public static int getMoveSpeedEffectAmplifier() {
      return client.player != null && client.player.hasEffect(MobEffects.SPEED)
         ? client.player.getEffect(MobEffects.SPEED).getAmplifier() + 1 : 0;
   }

   public static Block blockRelativeToPlayer(double offsetX, double offsetY, double offsetZ) {
      return client.level.getBlockState(client.player.blockPosition().offset((int)offsetX, (int)offsetY, (int)offsetZ)).getBlock();
   }

   public static boolean isForwardPressed() {
      return client.options.keyUp.isDown() && !client.options.keyDown.isDown();
   }

   public static float getMovementYawFromInput(float forwardInput, float sidewaysInput) {
      float yaw = Minecraft.getInstance().player.getYRot();
      boolean forward = forwardInput > 0.0F;

      boolean backward = forwardInput < 0.0F;

      boolean left = sidewaysInput > 0.0F;

      boolean right = sidewaysInput < 0.0F;

      boolean hasSidewaysInput = (left || right);

      boolean hasForwardInput = (forward || backward);

      if (forwardInput != 0.0F || sidewaysInput != 0.0F) {
         if (backward && !hasSidewaysInput) {
            return yaw + 180.0F;
         }

         if (forward && right) {
            return yaw + 45.0F;
         }

         if (forward && left) {
            return yaw - 45.0F;
         }

         if (!hasForwardInput && right) {
            return yaw + 90.0F;
         }

         if (!hasForwardInput && left) {
            return yaw - 90.0F;
         }

         if (backward && right) {
            return yaw + 135.0F;
         }

         if (backward) {
            return yaw - 135.0F;
         }
      }

      return yaw;
   }

   @EventHandler(
      priority = 200
   )
   public void onSprintPacket(SprintPacketEvent event) {
      if (!event.isSprinting()) {
         sprintTickCounter = 0;
      } else {
         sprintTickCounter++;
      }
   }

   public static boolean willFallIntoVoid() {
      if (client.player == null) {
         return false;
      } else {
         FallingPlayer prediction = new FallingPlayer(client.player);

         prediction.calculate(1);

         BlockPos below = new BlockPos((int)prediction.getX(), (int)(client.player.getY() - 0.1), (int)prediction.getZ());
         return client.level.getBlockState(below).getBlock() instanceof AirBlock && prediction.getMotion().y < 0.0;
      }
   }

   public static Vec3 getLastVelocity() {
      return lastPlayerVelocity;
   }

   public static float wrapDegrees(float angle) {
      float wrapped = angle % 360.0F;
      if (wrapped >= 180.0F) {
         wrapped -= 360.0F;
      }

      if (wrapped < -180.0F) {
         wrapped += 360.0F;
      }

      return wrapped;
   }

   public static double[] getMovementVector(double speed) {
      float forward = client.player.input.getMoveVector().y;
      float sideways = client.player.input.getMoveVector().x;
      float yaw = client.player.getYRot();
      if (forward != 0.0F) {
         if (sideways > 0.0F) {
            yaw += forward > 0.0F ? -45.0F : 45.0F;
         } else if (sideways < 0.0F) {
            yaw += forward > 0.0F ? 45.0F : -45.0F;
         }

         sideways = 0.0F;
         if (forward > 0.0F) {
            forward = 1.0F;
         } else if (forward < 0.0F) {
            forward = -1.0F;
         }
      }

      double sinYaw = Math.sin(Math.toRadians(yaw + 90.0F));
      double cosYaw = Math.cos(Math.toRadians(yaw + 90.0F));
      double x = (double)forward * speed * cosYaw + (double)sideways * speed * sinYaw;
      double z = (double)forward * speed * sinYaw - (double)sideways * speed * cosYaw;
      return new double[]{x, z};
   }

   public static boolean isEntityInFov(Entity entity, double fieldOfView) {
      if (fieldOfView >= 360.0) {
         return true;
      } else {
         Vec3 cameraPosition = client.player.getEyePosition(1.0F);
         Vec3 center = entity.getBoundingBox().getCenter();
         Vec3 delta = center.subtract(cameraPosition);
         double horizontalDistance = Mth.length(delta.x, delta.z);
         float targetYaw = (float)(Mth.atan2(delta.z, delta.x) * (180.0 / Math.PI)) - 90.0F;
         float targetPitch = (float)(-(Mth.atan2(delta.y, horizontalDistance) * (180.0 / Math.PI)));
         Rotation rotation = new Rotation(targetYaw, targetPitch);
         double yawDifference = (double)Mth.degreesDifferenceAbs(rotation.yaw, client.player.getYRot());
         double pitchDifference = (double)Mth.degreesDifferenceAbs(rotation.pitch, client.player.getXRot());
         double angularDistance = Math.hypot(yawDifference, pitchDifference);
         return angularDistance <= fieldOfView;
      }
   }

   public static boolean hasVerticalSpaceBelow(double distance) {
      for (int offset = 0; (double)offset < distance; offset += 2) {
         AABB box = client.player.getBoundingBox().move(0.0, (double)(-offset), 0.0);
         if (!client.level.collidesWithSuffocatingBlock(client.player, box)) {
            return true;
         }
      }

      return false;
   }

   public static void addVelocityInMovementDirection(double speed) {
      LocalPlayer player = client.player;
      if (player == null || !isMoving()) {
         return;
      }
      float sideways = client.player.input.getMoveVector().x;
      float forward = client.player.input.getMoveVector().y;
      double yawRadians = Math.toRadians(getMovementYawFromInput(forward, sideways));
      double x = (double)(-Mth.sin((float)yawRadians)) * speed;
      double z = (double)Mth.cos((float)yawRadians) * speed;
      player.push(x, 0.0, z);
   }

   public static float getHorizontalSpeed(Player player) {
      return player != null && client.level != null
         ? (float)Math.sqrt(player.getDeltaMovement().x * player.getDeltaMovement().x + player.getDeltaMovement().z * player.getDeltaMovement().z)
         : 0.0F;
   }

   public static boolean isFallingIntoVoid() {
      if (client.player == null) {
         return false;
      } else if (client.player.getY() < 0.0) {
         return true;
      } else {
         for (int y = (int)(client.player.getY() - 1.0); y >= 1; y--) {
            if (!client.level.getBlockState(BlockPos.containing(client.player.getX(), (double)y, client.player.getZ())).isAir()) {
               return false;
            }
         }

         return !client.player.onGround();
      }
   }

   public static void setJumpCooldown(int ticks) {
      jumpCooldownTicks = ticks;
   }

   public static float getMovementYaw() {
      if (client.player == null) {
         return 0.0F;
      } else {
         float yaw = client.player.getYRot();
         float diagonalOffset = 45.0F;
         ClientInput input = client.player.input;
         if (input.getMoveVector().y < 0.0F) {
            diagonalOffset = -45.0F;
            yaw += 180.0F;
         }

         if (input.keyPresses.left()) {
            yaw -= diagonalOffset;
            if (input.getMoveVector().y == 0.0F) {
               yaw -= 45.0F;
            }
         } else if (input.keyPresses.right()) {
            yaw += diagonalOffset;
            if (input.getMoveVector().y == 0.0F) {
               yaw += 45.0F;
            }
         }

         return (yaw % 360.0F + 360.0F) % 360.0F;
      }
   }

   public static void resetMotion() {
      if (client.player != null) {
         client.player.setDeltaMovement(0.0, client.player.getDeltaMovement().y, 0.0);
         ((dev.southside.mixin.accessors.ClientInputAccessor)client.player.input).southside$setMoveVector(net.minecraft.world.phys.Vec2.ZERO);
      }
   }

   public void registerEvents() {
      Southside.INSTANCE.getEventBus().subscribe(this);
   }

   public static void republishEntityPositions() {
      if (client.level != null) {
         for (Entity entity : client.level.entitiesForRendering()) {
            entity.setPos(entity.position());
         }
      }
   }

   public static void setAutoJumpEnabled(boolean enabled) {
      autoJumpEnabled = enabled;
   }

   public static boolean isOnClimbable() {
      BlockState state = client.level.getBlockState(client.player.blockPosition());
      return (state.is(BlockTags.CLIMBABLE)
         || !client.player.onGround() && client.player.getDeltaMovement().y < 0.0 && state.getBlock() instanceof LadderBlock);
   }

   @EventHandler
   public void onPacket(PacketEvent event) {
      if (event.getDirection().equals(PacketDirection.RECEIVE) && event.getPacket() instanceof ClientboundPlayerPositionPacket) {
         setbackTickCounter = 0;
      }
   }

   @EventHandler
   public void onClientTickPost(TickEvent event) {
      if (event.getState().equals(Stage.POST) && client.player != null) {
         lastPlayerVelocity = client.player.getDeltaMovement();
      }
   }

   public static boolean canSeeEntity(Entity entity) {
      Vec3 eyes = new Vec3(0.0, 0.0, 0.0);
      Vec3 target = new Vec3(0.0, 0.0, 0.0);
      ((MutableVec3d)eyes).set(client.player.getX(), client.player.getY() + (double)client.player.getEyeHeight(), client.player.getZ());
      ((MutableVec3d)target).set(entity.getX(), entity.getY(), entity.getZ());
      boolean feetVisible = client.level.clip(new ClipContext(eyes, target, net.minecraft.world.level.ClipContext.Block.COLLIDER, Fluid.NONE, client.player)).getType() == Type.MISS;

      ((MutableVec3d)target).set(entity.getX(), entity.getY() + (double)entity.getEyeHeight(), entity.getZ());
      boolean headVisible = client.level.clip(new ClipContext(eyes, target, net.minecraft.world.level.ClipContext.Block.COLLIDER, Fluid.NONE, client.player)).getType() == Type.MISS;

      return (feetVisible || headVisible);
   }

   public static boolean isInLiquid() {
      if (client.player.isUnderWater()) {
         return true;
      } else {
         boolean foundFluid = false;
         int y = (int)client.player.getBoundingBox().minY;

         for (int x = Mth.floor(client.player.getBoundingBox().minX); x < Mth.floor(client.player.getBoundingBox().maxX) + 1; x++) {
            for (int z = Mth.floor(client.player.getBoundingBox().minZ); z < Mth.floor(client.player.getBoundingBox().maxZ) + 1; z++) {
               BlockPos position = new BlockPos(x, y, z);
               BlockState state = client.level.getBlockState(position);
               Block block = state.getBlock();
               if (block != Blocks.AIR) {
                  if (!(block instanceof LiquidBlock)) {
                     return false;
                  }

                  foundFluid = true;
               }
            }
         }

         return foundFluid;
      }
   }
}
