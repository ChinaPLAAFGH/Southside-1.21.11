package dev.southside.module.impl.combat;

import cc.polyfrost.oneconfig.config.options.impl.Dropdown;
import cc.polyfrost.oneconfig.config.options.impl.Slider;
import cc.polyfrost.oneconfig.config.options.impl.Switch;
import dev.southside.Southside;
import dev.southside.orbit.EventHandler;
import dev.southside.event.Stage;
import dev.southside.event.events.RotationAppliedEvent;
import dev.southside.event.events.TickEvent;
import dev.southside.event.events.RotationEvent;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.module.impl.movement.NoSlow;
import dev.southside.utils.InventoryUtil;
import dev.southside.utils.misc.Pair;
import dev.southside.utils.combat.TargetFilter;
import dev.southside.utils.types.Rotation;
import dev.southside.utils.rotation.RotationUtils;
import java.util.Comparator;
import java.util.stream.StreamSupport;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

public class BowSpammer extends Module {
   private static final int AIM_TICKS = 3;
   public final Slider minRange = new Slider("Min Range", 10, 1, 100, 0.1F);
   public final Slider maxRange = new Slider("Max Range", 50, 1, 100, 0.1F);
   public final Switch predictMovement = new Switch("Predict Movement", true);
   public final Slider fieldOfView = new Slider("Fov", 360, 10, 360);
   public final Dropdown priority = new Dropdown("Priority", "Distance", "Distance", "Health");
   private BowSpamState state = BowSpamState.IDLE;
   private RangedWeaponType weaponType = RangedWeaponType.NONE;
   private LivingEntity target;
   private int aimTicks;
   private int previousSlot = -1;
   public static boolean active;

   public BowSpammer() {
      super(Category.Combat, "BowSpammer", "Rapidly draws and fires bow/crossbow at targets");
   }

   @Override
   public void initPostRunnable() {
      super.initPostRunnable();
      this.linkMinMax(this.minRange, this.maxRange);
   }

   @Override
   public void onEnable() {
      this.state = BowSpamState.IDLE;
      this.weaponType = RangedWeaponType.NONE;
      this.target = null;
      this.aimTicks = 0;
      this.previousSlot = -1;
      active = false;
   }

   @Override
   public void onDisable() {
      if (minecraftClient.player != null) {
         if (this.state == BowSpamState.DRAWING) {
            minecraftClient.options.keyUse.setDown(false);
         }
         this.restoreSlot();
      }
      this.clearState();
   }

   private void clearState() {
      this.state = BowSpamState.IDLE;
      this.weaponType = RangedWeaponType.NONE;
      this.target = null;
      this.aimTicks = 0;
      active = false;
   }

   public void resetState() {
      minecraftClient.options.keyUse.setDown(false);
      if (this.previousSlot != -1 && minecraftClient.player != null) {
         this.restoreSlot();
      }
      this.clearState();
   }

   private void restoreSlot() {
      if (this.previousSlot != -1) {
         minecraftClient.player.getInventory().setSelectedSlot(this.previousSlot);
         this.previousSlot = -1;
      }
   }

   @EventHandler
   public void onTick(TickEvent event) {
      if (event.getState() != Stage.PRE
         || Minecraft.getInstance() == null
         || Minecraft.getInstance().player == null
         || Minecraft.getInstance().level == null) {
         return;
      }
      NoSlow noSlow = Southside.INSTANCE.getModuleManager().getModuleByClass(NoSlow.class);
      if (!noSlow.isEnabled() || noSlow.old.getValue()) {
         if (this.state != BowSpamState.IDLE) {
            this.resetState();
         }
         this.setSuffix(noSlow.isEnabled() ? "NoSlow Old" : "NoSlow OFF");
         return;
      }
      if (!this.hasArrows()) {
         if (this.state != BowSpamState.IDLE) {
            this.resetState();
         }
         this.setSuffix("No Arrows");
         return;
      }
      switch (this.state) {
         case IDLE -> this.onIdleTick();
         case SWAPPING -> this.onSwappingTick();
         case DRAWING -> this.onDrawingTick();
         case AIMING -> this.onAimingTick();
         case FIRING -> this.onFiringTick();
      }
      active = this.state != BowSpamState.IDLE;
   }

   @EventHandler(priority = -100)
   public void onUpdate(RotationEvent event) {
      if (Minecraft.getInstance() == null || Minecraft.getInstance().player == null || Minecraft.getInstance().level == null) {
         return;
      }
      if ((this.state == BowSpamState.AIMING || this.state == BowSpamState.FIRING) && this.target != null && this.target.isAlive()) {
         Rotation rotation = this.calculateBowRotation(this.target);
         if (rotation != null) {
            RotationUtils.rotationList.add(new Pair<>(rotation, 2));
         }
      }
   }

   @EventHandler(priority = -200)
   public void onPreInputTick(RotationAppliedEvent event) {
      if (minecraftClient.player == null || this.state != BowSpamState.FIRING || this.weaponType != RangedWeaponType.CROSSBOW) {
         return;
      }
      ItemStack mainHand = minecraftClient.player.getMainHandItem();
      if (mainHand.getItem() instanceof CrossbowItem && CrossbowItem.isCharged(mainHand)) {
         minecraftClient.gameMode.useItem(minecraftClient.player, InteractionHand.MAIN_HAND);
         this.restoreSlot();
         this.aimTicks = 0;
         this.state = BowSpamState.IDLE;
         active = false;
         this.setSuffix("Fired");
      }
   }

   private void onIdleTick() {
      this.target = this.findTarget();
      if (this.target == null) {
         this.setSuffix("No Target");
         return;
      }
      int weaponSlot = this.findBestWeaponSlot();
      if (weaponSlot == -1) {
         this.setSuffix("No Weapon");
         return;
      }
      ItemStack stack = minecraftClient.player.getInventory().getItem(weaponSlot);
      if (stack.getItem() instanceof BowItem) {
         this.weaponType = RangedWeaponType.BOW;
      } else {
         if (!(stack.getItem() instanceof CrossbowItem)) {
            this.setSuffix("No Weapon");
            return;
         }
         this.weaponType = RangedWeaponType.CROSSBOW;
         if (CrossbowItem.isCharged(stack)) {
            if (minecraftClient.player.getInventory().getSelectedSlot() != weaponSlot) {
               this.previousSlot = minecraftClient.player.getInventory().getSelectedSlot();
               minecraftClient.player.getInventory().setSelectedSlot(weaponSlot);
            }
            this.beginAiming();
            return;
         }
      }
      if (minecraftClient.player.getInventory().getSelectedSlot() == weaponSlot) {
         this.beginDrawing();
      } else {
         this.previousSlot = minecraftClient.player.getInventory().getSelectedSlot();
         minecraftClient.player.getInventory().setSelectedSlot(weaponSlot);
         this.state = BowSpamState.SWAPPING;
         this.setSuffix("Swapping");
      }
   }

   private void onSwappingTick() {
      if (!this.isRangedWeapon(minecraftClient.player.getMainHandItem())) {
         this.resetState();
         return;
      }
      this.target = this.findTarget();
      if (this.target == null) {
         this.resetState();
      } else {
         this.beginDrawing();
      }
   }

   private void beginDrawing() {
      this.state = BowSpamState.DRAWING;
      this.aimTicks = 0;
      minecraftClient.options.keyUse.setDown(true);
      this.setSuffix("Drawing");
   }

   private void onDrawingTick() {
      ItemStack mainHand = minecraftClient.player.getMainHandItem();
      if (!this.isRangedWeapon(mainHand)) {
         this.resetState();
         return;
      }
      if (!minecraftClient.player.isUsingItem() && this.aimTicks > 1) {
         if (this.weaponType == RangedWeaponType.CROSSBOW && CrossbowItem.isCharged(mainHand)) {
            minecraftClient.options.keyUse.setDown(false);
            this.beginAiming();
         } else {
            this.resetState();
         }
         return;
      }
      this.target = this.findTarget();
      if (this.target == null) {
         minecraftClient.options.keyUse.setDown(false);
         this.resetState();
         return;
      }
      this.aimTicks++;
      if (this.weaponType == RangedWeaponType.BOW) {
         if (minecraftClient.player.getTicksUsingItem() >= 20) {
            this.beginAiming();
         } else {
            this.setSuffix("Bow " + minecraftClient.player.getTicksUsingItem() + "/20");
         }
      } else if (CrossbowItem.isCharged(mainHand)) {
         minecraftClient.options.keyUse.setDown(false);
         this.beginAiming();
      } else {
         this.setSuffix("Loading...");
      }
   }

   private void beginAiming() {
      this.state = BowSpamState.AIMING;
      this.aimTicks = 0;
      this.setSuffix("Aiming");
   }

   private void onAimingTick() {
      ItemStack mainHand = minecraftClient.player.getMainHandItem();
      if (this.weaponType == RangedWeaponType.BOW) {
         if (!(mainHand.getItem() instanceof BowItem) || !minecraftClient.player.isUsingItem()) {
            this.resetState();
            return;
         }
      } else if (!(mainHand.getItem() instanceof CrossbowItem) || !CrossbowItem.isCharged(mainHand)) {
         this.resetState();
         return;
      }
      this.target = this.findTarget();
      if (this.target == null) {
         if (this.weaponType == RangedWeaponType.BOW) {
            minecraftClient.options.keyUse.setDown(false);
         }
         this.resetState();
         return;
      }
      this.aimTicks++;
      if (this.aimTicks >= AIM_TICKS) {
         this.state = BowSpamState.FIRING;
         this.setSuffix("Firing");
      } else {
         this.setSuffix("Aim " + this.aimTicks + "/" + AIM_TICKS);
      }
   }

   private void onFiringTick() {
      if (this.weaponType == RangedWeaponType.BOW) {
         minecraftClient.gameMode.releaseUsingItem(minecraftClient.player);
         minecraftClient.options.keyUse.setDown(false);
         this.restoreSlot();
         this.aimTicks = 0;
         this.state = BowSpamState.IDLE;
         this.setSuffix("Fired");
      }
   }

   private boolean isRangedWeapon(ItemStack stack) {
      return stack != null && !stack.isEmpty() && (stack.getItem() instanceof BowItem || stack.getItem() instanceof CrossbowItem);
   }

   private boolean hasArrows() {
      return minecraftClient.player != null && InventoryUtil.findInventorySlot(Items.ARROW, Items.TIPPED_ARROW, Items.SPECTRAL_ARROW).isValid();
   }

   public int findBestWeaponSlot() {
      if (minecraftClient.player == null) {
         return -1;
      }
      int bowSlot = -1;
      double bestBowScore = -1.0;
      int crossbowSlot = -1;
      double bestCrossbowScore = -1.0;
      int chargedCrossbowSlot = -1;
      double bestChargedCrossbowScore = -1.0;
      for (int slot = 0; slot <= 8; slot++) {
         ItemStack stack = minecraftClient.player.getInventory().getItem(slot);
         if (stack.isEmpty()) {
            continue;
         }
         if (stack.getItem() instanceof BowItem) {
            double score = InventoryUtil.getBowScore(stack);
            if (score > bestBowScore || bowSlot == -1) {
               bestBowScore = score;
               bowSlot = slot;
            }
         } else if (stack.getItem() instanceof CrossbowItem) {
            double score = InventoryUtil.getCrossbowScore(stack);
            if (CrossbowItem.isCharged(stack)) {
               if (score > bestChargedCrossbowScore || chargedCrossbowSlot == -1) {
                  bestChargedCrossbowScore = score;
                  chargedCrossbowSlot = slot;
               }
            } else if (score > bestCrossbowScore || crossbowSlot == -1) {
               bestCrossbowScore = score;
               crossbowSlot = slot;
            }
         }
      }
      return chargedCrossbowSlot != -1 ? chargedCrossbowSlot : bowSlot != -1 ? bowSlot : crossbowSlot;
   }

   public LivingEntity findTarget() {
      if (minecraftClient.level == null || minecraftClient.player == null) {
         return null;
      }
      double minimum = this.minRange.getValue().doubleValue();
      double maximum = this.maxRange.getValue().doubleValue();
      return StreamSupport.stream(minecraftClient.level.entitiesForRendering().spliterator(), false)
         .filter(LivingEntity.class::isInstance)
         .map(LivingEntity.class::cast)
         .filter(TargetFilter::isValidTarget)
         .filter(entity -> isWithinRange(minimum, maximum, entity))
         .filter(minecraftClient.player::hasLineOfSight)
         .filter(this::isInFov)
         .sorted(this.getTargetComparator())
         .findFirst()
         .orElse(null);
   }

   private static boolean isWithinRange(double minimum, double maximum, LivingEntity entity) {
      double distance = minecraftClient.player.distanceTo(entity);
      return distance >= minimum && distance <= maximum;
   }

   private boolean isInFov(LivingEntity entity) {
      float maxAngle = this.fieldOfView.getValue().floatValue();
      return RotationUtils.getAngleDifferenceToEntity(entity) <= maxAngle;
   }

   private Comparator<LivingEntity> getTargetComparator() {
      return this.priority.options[this.priority.getValue()].equalsIgnoreCase("Health")
         ? Comparator.comparingDouble(LivingEntity::getHealth)
         : Comparator.comparingDouble(entity -> entity.distanceTo(minecraftClient.player));
   }

   public Rotation calculateBowRotation(LivingEntity entity) {
      Vec3 lerpPosition = (entity.getInterpolation() == null ? entity.position() : entity.getInterpolation().position());
      double distance = minecraftClient.player.distanceTo(entity);
      double predictedX = lerpPosition.x;
      double predictedZ = lerpPosition.z;
      if (this.predictMovement.getValue()) {
         Vec3 velocity = new Vec3(entity.getX() - entity.xOld, entity.getY() - entity.yOld, entity.getZ() - entity.zOld);
         predictedX += velocity.x * distance * 0.8;
         predictedZ += velocity.z * distance * 0.8;
      }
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
      if (Float.isNaN(pitch)) {
         pitch = (float)(-Math.atan2(deltaY, horizontalDistance) * 180.0 / Math.PI);
      }
      return new Rotation(yaw, pitch);
   }

   private enum BowSpamState {
      IDLE,
      SWAPPING,
      DRAWING,
      AIMING,
      FIRING
   }

   private enum RangedWeaponType {
      NONE,
      BOW,
      CROSSBOW
   }
}
