package dev.southside.utils.trajectory;

import dev.southside.utils.MinecraftInstance;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.entity.projectile.hurtingprojectile.DragonFireball;
import net.minecraft.world.entity.projectile.hurtingprojectile.LargeFireball;
import net.minecraft.world.entity.projectile.hurtingprojectile.WitherSkull;
import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEgg;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownExperienceBottle;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.EggItem;
import net.minecraft.world.item.EnderpearlItem;
import net.minecraft.world.item.ExperienceBottleItem;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SnowballItem;
import net.minecraft.world.item.ThrowablePotionItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;

public class TrajectorySimulator {
   public static final MutableBlockPos blockPosMutable = new MutableBlockPos();
   public static final Vector3d currentPos = new Vector3d();
   public static final Vector3d stepStart = new Vector3d();
   public final Vector3d position = new Vector3d();
   public final Vector3d velocity = new Vector3d();
   public double gravity;
   public double drag;
   public double waterDrag;

   public Vector3d toVector3d(Vec3 vector) {
      return new Vector3d(vector.x, vector.y, vector.z);
   }

   public Vec3 toVec3d(Vector3d vector) {
      return new Vec3(vector.x, vector.y, vector.z);
   }

   public boolean setupFromTrackedEntity(Entity entity, boolean includeTnt, float tickDelta) {
      if (entity instanceof AbstractArrow projectile && projectile.isInGround()) {
         return false;
      }
      if (entity instanceof Arrow) {
         setupFromEntityVelocity(entity, 0.05F, 0.6, tickDelta);
      } else if (entity instanceof ThrownEnderpearl || entity instanceof Snowball || entity instanceof ThrownEgg) {
         setupFromEntityVelocity(entity, 0.03, 0.8, tickDelta);
      } else if (entity instanceof ThrownTrident) {
         setupFromEntityVelocity(entity, 0.05F, 0.99, tickDelta);
      } else if (entity instanceof ThrownExperienceBottle) {
         setupFromEntityVelocity(entity, 0.07, 0.8, tickDelta);
      } else if (entity instanceof ThrowableProjectile) {
         setupFromEntityVelocity(entity, 0.05, 0.8, tickDelta);
      } else if (entity instanceof WitherSkull || entity instanceof LargeFireball || entity instanceof DragonFireball) {
         setupFromEntityVelocity(entity, 0.0, 0.8, tickDelta);
      } else if (includeTnt && entity instanceof PrimedTnt) {
         setupFromEntityVelocity(entity, 0.05F, 0.8, tickDelta);
      } else {
         return false;
      }
      if (entity.isNoGravity()) {
         gravity = 0.0;
      }
      return true;
   }

   public void setupFromRotation(Entity entity, double pitchOffset, double speed, double spreadRadians,
      double gravity, double waterDrag, boolean inheritVelocity, boolean ignoreVerticalVelocity, float tickDelta) {
      position.set(toVector3d(entity.getPosition(tickDelta))).add(0.0, (double) entity.getEyeHeight(entity.getPose()), 0.0);
      double yaw = (double) Mth.lerp(tickDelta, entity.yRotO, entity.getYRot());
      double pitch = (double) Mth.lerp(tickDelta, entity.xRotO, entity.getXRot());
      double directionX;
      double directionY;
      double directionZ;
      if (spreadRadians == 0.0) {
         directionX = -Math.sin(yaw * 0.017453292) * Math.cos(pitch * 0.017453292);
         directionY = -Math.sin((pitch + pitchOffset) * 0.017453292);
         directionZ = Math.cos(yaw * 0.017453292) * Math.cos(pitch * 0.017453292);
      } else {
         Vec3 axis = entity.getUpVector(1.0F);
         Quaterniond spread = new Quaterniond().setAngleAxis(spreadRadians, axis.x, axis.y, axis.z);
         Vec3 look = entity.getViewVector(1.0F);
         Vector3d direction = new Vector3d(look.x, look.y, look.z);
         direction.rotate(spread);
         directionX = direction.x;
         directionY = direction.y;
         directionZ = direction.z;
      }
      velocity.set(directionX, directionY, directionZ).normalize().mul(speed);
      if (inheritVelocity) {
         Vec3 movement = entity.getDeltaMovement();
         double verticalVelocity = entity.onGround() || ignoreVerticalVelocity ? 0.0 : movement.y;
         velocity.add(movement.x, verticalVelocity, movement.z);
      }
      this.gravity = gravity;
      drag = 0.99;
      this.waterDrag = waterDrag;
   }

   public void setupFishingBobber(Entity entity, float tickDelta) {
      double yaw = (double) Mth.lerp(tickDelta, entity.yRotO, entity.getYRot());
      double pitch = (double) Mth.lerp(tickDelta, entity.xRotO, entity.getXRot());
      double yawCos = Math.cos(-yaw * (float) (Math.PI / 180.0) - (float) Math.PI);
      double yawSin = Math.sin(-yaw * (float) (Math.PI / 180.0) - (float) Math.PI);
      double pitchCos = -Math.cos(-pitch * (float) (Math.PI / 180.0));
      double pitchSin = Math.sin(-pitch * (float) (Math.PI / 180.0));
      position.set(toVector3d(entity.getPosition(tickDelta)))
         .sub(yawSin * 0.3, 0.0, yawCos * 0.3).add(0.0, (double) entity.getEyeHeight(entity.getPose()), 0.0);
      velocity.set(-yawSin, Mth.clamp(-(pitchSin / pitchCos), -5.0, 5.0), -yawCos);
      double length = velocity.length();
      velocity.mul(0.6 / length + 0.5, 0.6 / length + 0.5, 0.6 / length + 0.5);
      gravity = 0.03;
      drag = 0.92;
      waterDrag = 0.0;
   }

   public boolean setupFromItem(Entity entity, ItemStack stack, double spreadRadians,
      boolean inheritVelocity, boolean includeTnt, boolean ignoreVerticalVelocity, float tickDelta) {
      Item item = stack.getItem();
      if (item instanceof BowItem) {
         double pull = (double) BowItem.getPowerForTime(MinecraftInstance.client.player.getTicksUsingItem());
         if (pull <= 0.0) {
            return false;
         }
         setupFromRotation(entity, 0.0, pull * 3.0, spreadRadians, 0.05F, 0.6, inheritVelocity, ignoreVerticalVelocity, tickDelta);
      } else if (item instanceof CrossbowItem) {
         if (!CrossbowItem.isCharged(stack)) {
            return false;
         }
         double projectileGravity = CrossbowItem.isCharged(stack) ? 0.0 : (double) 0.05F;
         setupFromRotation(entity, 0.0, (double) CrossbowItem.getShootingPower(ChargedProjectiles.of(stack)),
            spreadRadians, projectileGravity, 0.6, inheritVelocity, ignoreVerticalVelocity, tickDelta);
      } else if (item instanceof FishingRodItem) {
         setupFishingBobber(entity, tickDelta);
      } else if (item instanceof TridentItem) {
         setupFromRotation(entity, 0.0, 2.5, spreadRadians, 0.05F, 0.99, inheritVelocity, ignoreVerticalVelocity, tickDelta);
      } else if (item instanceof SnowballItem || item instanceof EggItem || item instanceof EnderpearlItem) {
         setupFromRotation(entity, 0.0, 1.5, spreadRadians, 0.03, 0.8, inheritVelocity, ignoreVerticalVelocity, tickDelta);
      } else if (item instanceof ExperienceBottleItem) {
         setupFromRotation(entity, -20.0, 0.7, spreadRadians, 0.07, 0.8, inheritVelocity, ignoreVerticalVelocity, tickDelta);
      } else if (item instanceof ThrowablePotionItem) {
         setupFromRotation(entity, -20.0, 0.5, spreadRadians, 0.05, 0.8, inheritVelocity, ignoreVerticalVelocity, tickDelta);
      } else if (includeTnt && item.equals(Items.TNT)) {
         setupFromRotation(entity, 0.0, 1.5, spreadRadians, 0.05, 0.8, inheritVelocity, ignoreVerticalVelocity, tickDelta);
      } else {
         return false;
      }
      return true;
   }

   public void setupFromEntityVelocity(Entity entity, double gravity, double waterDrag, float tickDelta) {
      // Tracked entities use the original float-precision position sample.
      position.set(entity.getPosition(tickDelta).toVector3f());
      Vec3 movement = entity.getDeltaMovement();
      velocity.set(movement.x, movement.y, movement.z);
      this.gravity = gravity;
      drag = 0.99;
      this.waterDrag = waterDrag;
   }

   public boolean isInWater() {
      blockPosMutable.set(position.x, position.y, position.z);
      FluidState fluid = MinecraftInstance.client.level.getFluidState(blockPosMutable);
      if (fluid.getType() != Fluids.WATER && fluid.getType() != Fluids.FLOWING_WATER) {
         return false;
      }
      return position.y - (double) ((int) position.y) <= (double) fluid.getOwnHeight();
   }

   public HitResult raycast() {
      Vec3 entityRayStart = toVec3d(stepStart);
      ClientLevel world = MinecraftInstance.client.level;
      Vec3 end = toVec3d(currentPos);
      Fluid fluids = waterDrag != 0.0 ? Fluid.NONE : Fluid.ANY;
      HitResult hit = world.clip(new ClipContext(entityRayStart, end, Block.COLLIDER, fluids, MinecraftInstance.client.player));
      if (hit.getType() != Type.MISS) {
         entityRayStart = hit.getLocation();
      }
      EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(
         MinecraftInstance.client.level, MinecraftInstance.client.player, entityRayStart, toVec3d(currentPos),
         new AABB(position.x, position.y, position.z, position.x, position.y, position.z)
            .expandTowards(MinecraftInstance.client.player.getDeltaMovement()).inflate(1.0),
         TrajectorySimulator::isHitTarget, 0.3F
      );
      return entityHit == null ? hit : entityHit;
   }

   public static boolean isHitTarget(Entity entity) {
      return !entity.isSpectator() && entity.isAlive() && entity.isPickable();
   }

   public HitResult step() {
      stepStart.set(position);
      position.add(velocity);
      velocity.mul(isInWater() ? waterDrag : drag);
      velocity.sub(0.0, gravity, 0.0);
      if (position.y < (double) MinecraftInstance.client.level.getMinY()) {
         return new MissHitResult(toVec3d(position));
      }
      int chunkX = (int) (position.x / 16.0);
      int chunkZ = (int) (position.z / 16.0);
      if (!MinecraftInstance.client.level.getChunkSource().hasChunk(chunkX, chunkZ)) {
         return new MissHitResult(toVec3d(position));
      }
      currentPos.set(position);
      HitResult hit = raycast();
      return hit.getType() == Type.MISS ? null : hit;
   }
}
