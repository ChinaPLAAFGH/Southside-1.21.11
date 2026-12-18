package dev.southside.module.impl.combat;

import cc.polyfrost.oneconfig.config.options.impl.Dropdown;
import cc.polyfrost.oneconfig.config.options.impl.Slider;
import cc.polyfrost.oneconfig.config.options.impl.Switch;
import dev.southside.Southside;
import dev.southside.orbit.EventHandler;
import dev.southside.event.Stage;
import dev.southside.event.events.RotationAppliedEvent;
import dev.southside.event.events.Render3DEvent;
import dev.southside.event.events.TickEvent;
import dev.southside.event.events.RotationEvent;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.module.impl.movement.StrafeFix;
import dev.southside.utils.misc.Pair;
import dev.southside.utils.combat.TargetFilter;
import dev.southside.utils.types.Rotation;
import dev.southside.utils.rotation.RotationUtils;
import dev.southside.utils.render.ColorUtil;
import dev.southside.render.Render3D;
import java.awt.Color;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class BowAimAssist extends Module {
   private static final int SHOT_ALIGNMENT_TICKS = 3;
   private static final double PROJECTILE_DRAG = 0.99;
   public final Slider fov = new Slider("Fov", 180, 10, 360);
   public final Slider range = new Slider("Range", 100, 1, 200);
   public final Dropdown priority = new Dropdown("Priority", "Range", "Angle", "Range");
   public final Switch autoRelease = new Switch("AutoRelease", true);
   public final Switch rotationShot = new Switch("RotationShot", true);
   public final Switch prediction = new Switch("Prediction", true);
   private LivingEntity target;
   private Vec3 predictedPosition;
   private int shotAlignmentTicks;
   private boolean shotInProgress;

   public BowAimAssist() {
      super(Category.Combat, "BowAimAssist");
   }

   @Override
   public void initPostRunnable() {
      super.initPostRunnable();
      this.hideIf(this.autoRelease.getLabel(), () -> false);
      this.hideIf(this.rotationShot.getLabel(), () -> false);
      this.hideIf(this.prediction.getLabel(), () -> false);
   }

   @EventHandler
   public void onUpdate(RotationEvent event) {
      if (Minecraft.getInstance() == null || Minecraft.getInstance().player == null || Minecraft.getInstance().level == null) {
         return;
      }
      ItemStack mainHand = minecraftClient.player.getMainHandItem();
      boolean drawingBow = mainHand != null && mainHand.getItem() == Items.BOW && minecraftClient.player.isUsingItem();
      boolean chargedCrossbow = mainHand != null && mainHand.getItem() == Items.CROSSBOW && CrossbowItem.isCharged(mainHand);
      if (!drawingBow && !chargedCrossbow) {
         this.target = null;
         this.resetShot();
         return;
      }
      this.target = this.findTarget();
      if (this.target == null) {
         this.resetShot();
         return;
      }
      if (drawingBow) {
         Rotation rotation = this.calculateArrowRotation(this.target);
         this.predictedPosition = null;
         this.requestRotation(rotation);
         if (this.autoRelease.getValue() && minecraftClient.player.getTicksUsingItem() >= 20) {
            minecraftClient.gameMode.releaseUsingItem(minecraftClient.player);
         }
         return;
      }

      Rotation rotation;
      if (this.prediction.getValue()) {
         this.predictedPosition = this.predictTargetPosition(this.target);
         Vec3 eyePos = minecraftClient.player.getEyePosition();
         double deltaX = this.predictedPosition.x - eyePos.x;
         double deltaY = this.predictedPosition.y - eyePos.y;
         double deltaZ = this.predictedPosition.z - eyePos.z;
         double horizontalDistance = Math.sqrt(deltaX * deltaX + deltaZ * deltaZ);
         float yaw = (float)(Math.atan2(deltaZ, deltaX) * 180.0 / Math.PI) - 90.0F;
         float pitch = (float)(-(Math.atan2(deltaY, horizontalDistance) * 180.0 / Math.PI));
         rotation = new Rotation(yaw, pitch);
      } else {
         this.predictedPosition = null;
         rotation = this.calculateArrowRotation(this.target);
      }
      if (this.rotationShot.getValue()) {
         if (this.shotInProgress) {
            this.shotAlignmentTicks++;
            this.requestRotation(rotation);
            minecraftClient.options.keyUse.setDown(false);
         }
      } else {
         this.requestRotation(rotation);
      }
   }

   private void resetShot() {
      this.predictedPosition = null;
      this.shotAlignmentTicks = 0;
      this.shotInProgress = false;
   }

   private void requestRotation(Rotation rotation) {
      RotationUtils.rotationList.add(new Pair<>(rotation, 0));
      RotationUtils.strafeFixMode = Southside.INSTANCE.getModuleManager().getModuleByClass(StrafeFix.class).resolveMoveFixMode();
   }

   @EventHandler
   public void onTick(TickEvent event) {
      if (event.getState() != Stage.PRE || minecraftClient.player == null) {
         return;
      }
      ItemStack mainHand = minecraftClient.player.getMainHandItem();
      boolean chargedCrossbow = mainHand != null && mainHand.getItem() == Items.CROSSBOW && CrossbowItem.isCharged(mainHand);
      if (this.rotationShot.getValue() && chargedCrossbow && minecraftClient.options.keyUse.isDown() && this.target != null && !this.shotInProgress) {
         this.shotInProgress = true;
         this.shotAlignmentTicks = 0;
         minecraftClient.options.keyUse.setDown(false);
      }
   }

   @EventHandler(priority = -200)
   public void onPreInputTick(RotationAppliedEvent event) {
      if (minecraftClient.player == null) {
         return;
      }
      ItemStack mainHand = minecraftClient.player.getMainHandItem();
      if (mainHand != null && this.shotInProgress && mainHand.getItem() == Items.CROSSBOW
         && CrossbowItem.isCharged(mainHand) && this.shotAlignmentTicks >= SHOT_ALIGNMENT_TICKS) {
         this.shotInProgress = false;
         this.shotAlignmentTicks = 0;
         minecraftClient.gameMode.useItem(minecraftClient.player, InteractionHand.MAIN_HAND);
      }
   }

   public LivingEntity findTarget() {
      Stream<LivingEntity> candidates = StreamSupport.stream(minecraftClient.level.entitiesForRendering().spliterator(), false)
         .filter(LivingEntity.class::isInstance)
         .map(LivingEntity.class::cast)
         .filter(TargetFilter::isValidTarget)
         .filter(this::isInRange)
         .filter(minecraftClient.player::hasLineOfSight)
         .filter(this::isInFov);
      if (this.priority.options[this.priority.getValue()].equalsIgnoreCase("Range")) {
         candidates = candidates.sorted(Comparator.comparingDouble(entity -> entity.distanceTo(minecraftClient.player)));
      } else if (this.priority.options[this.priority.getValue()].equalsIgnoreCase("Angle")) {
         candidates = candidates.sorted(Comparator.comparingDouble(RotationUtils::getAngleDifferenceToEntity));
      }
      List<LivingEntity> targets = candidates.toList();
      return targets.isEmpty() ? null : targets.get(0);
   }

   private boolean isInRange(LivingEntity entity) {
      return minecraftClient.player.distanceTo(entity) <= this.range.getValue().doubleValue();
   }

   private boolean isInFov(LivingEntity entity) {
      float maxAngle = this.fov.getValue().floatValue();
      return RotationUtils.getAngleDifferenceToEntity(entity) <= maxAngle;
   }

   private Vec3 getLerpTargetPosition(LivingEntity entity) {
      return (entity.getInterpolation() == null ? entity.position() : entity.getInterpolation().position());
   }

   public Vec3 predictTargetPosition(LivingEntity entity) {
      Vec3 lerpPosition = this.getLerpTargetPosition(entity);
      Vec3 center = lerpPosition.add(0.0, (double)entity.getBbHeight() / 2.0, 0.0);
      double distance = minecraftClient.player.getEyePosition().distanceTo(center);
      int travelTicks = this.predictTravelTicks(distance, 3.15);
      Vec3 velocity = new Vec3(entity.getX() - entity.xo, entity.getY() - entity.yo, entity.getZ() - entity.zo);
      double x = lerpPosition.x + velocity.x * (double)travelTicks;
      double y = lerpPosition.y + velocity.y * (double)travelTicks;
      double z = lerpPosition.z + velocity.z * (double)travelTicks;
      return new Vec3(x, y + (double)entity.getBbHeight() / 2.0, z);
   }

   public int predictTravelTicks(double distance, double initialSpeed) {
      double travelled = 0.0;
      double speed = initialSpeed;
      int ticks = 0;
      while (travelled < distance && ticks < 100) {
         travelled += speed;
         speed *= PROJECTILE_DRAG;
         ticks++;
      }
      return ticks;
   }

   public Rotation calculateArrowRotation(LivingEntity entity) {
      Vec3 lerpPosition = this.getLerpTargetPosition(entity);
      double distance = minecraftClient.player.distanceTo(entity);
      Vec3 velocity = new Vec3(entity.getX() - entity.xOld, entity.getY() - entity.yOld, entity.getZ() - entity.zOld);
      double predictedX = lerpPosition.x + velocity.x * distance * 0.8;
      double predictedZ = lerpPosition.z + velocity.z * distance * 0.8;
      double deltaX = predictedX - minecraftClient.player.getX();
      double deltaZ = predictedZ - minecraftClient.player.getZ();
      double deltaY = lerpPosition.y + 1.0
         - (minecraftClient.player.getY() + (double)minecraftClient.player.getEyeHeight(minecraftClient.player.getPose()));
      double horizontalDistance = Math.sqrt(deltaX * deltaX + deltaZ * deltaZ);
      float yaw = (float)(Math.atan2(deltaZ, deltaX) * 180.0 / Math.PI) - 90.0F;
      float horizontalRange = (float)horizontalDistance;
      float heightDifference = (float)deltaY;
      float speed = 1.0F;
      float gravity = 0.006F;
      float discriminant = speed * speed * speed * speed
         - gravity * (gravity * horizontalRange * horizontalRange + 2.0F * heightDifference * speed * speed);
      float pitch = -(float)Math.toDegrees(Math.atan((speed * speed - Math.sqrt(discriminant)) / (gravity * horizontalRange)));
      return new Rotation(yaw, pitch);
   }

   @EventHandler
   public void onRender3D(Render3DEvent event) {
      if (this.target == null) {
         return;
      }
      Color healthColor = ColorUtil.getHealthColor(this.target.getHealth(), 20.0F);
      float tickDelta = event.tickDelta;
      if (this.prediction.getValue() && this.predictedPosition != null) {
         double halfWidth = (double)this.target.getBbWidth() / 2.0;
         double height = this.target.getBbHeight();
         AABB predictedBox = new AABB(
            this.predictedPosition.x - halfWidth, this.predictedPosition.y, this.predictedPosition.z - halfWidth,
            this.predictedPosition.x + halfWidth, this.predictedPosition.y + height, this.predictedPosition.z + halfWidth
         );
         Render3D.quadBatch.addBoxFaces(predictedBox, new Color(100, 200, 255, 70));
         Render3D.lineBatch.addBoxEdges(predictedBox, new Color(100, 200, 255, 150));
      }
      double deltaX = this.target.getX() - this.target.xo;
      double deltaY = this.target.getY() - this.target.yo;
      double deltaZ = this.target.getZ() - this.target.zo;
      AABB targetBox = this.target.getBoundingBox().inflate(0.2).move(
         -deltaX + deltaX * (double)tickDelta, -deltaY + deltaY * (double)tickDelta, -deltaZ + deltaZ * (double)tickDelta
      );
      Render3D.quadBatch.addBoxFaces(targetBox, new Color(healthColor.getRed(), healthColor.getGreen(), healthColor.getBlue(), 100));
      Render3D.lineBatch.addBoxEdges(targetBox, new Color(healthColor.getRed(), healthColor.getGreen(), healthColor.getBlue(), 150));
   }
}
