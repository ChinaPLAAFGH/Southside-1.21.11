package dev.southside.module.impl.combat;

import cc.polyfrost.oneconfig.config.core.OneColor;
import cc.polyfrost.oneconfig.config.options.impl.Dropdown;
import cc.polyfrost.oneconfig.config.options.impl.Slider;
import cc.polyfrost.oneconfig.config.options.impl.Switch;
import dev.southside.Southside;
import dev.southside.module.impl.player.Stealer;
import dev.southside.orbit.EventHandler;
import dev.southside.event.events.PlayerTickEvent;
import dev.southside.event.events.RotationAppliedEvent;
import dev.southside.event.events.Render3DEvent;
import dev.southside.event.events.TickEvent;
import dev.southside.event.events.RotationEvent;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.module.impl.movement.NoSlow;
import dev.southside.module.impl.player.AutoTool;
import dev.southside.module.impl.render.OldHitting;
import dev.southside.module.impl.world.Scaffold;
import dev.southside.utils.AttackCounter;
import dev.southside.utils.misc.Pair;
import dev.southside.utils.math.RandomUtils;
import dev.southside.utils.TimerUtil;
import dev.southside.utils.combat.TargetFilter;
import dev.southside.utils.math.RayBoxIntersection;
import dev.southside.utils.types.Rotation;
import dev.southside.utils.network.PacketUtils;
import dev.southside.utils.player.AimRotationUtil;
import dev.southside.utils.player.PlayerUtils;
import dev.southside.utils.rotation.RotationUtils;
import dev.southside.utils.render.ColorUtil;
import dev.southside.utils.render.EntityEffectRenderer;
import dev.southside.render.Render3D;
import dev.southside.utils.render.WorldRenderBatch;
import dev.southside.utils.raytrace.ClientRayTraceUtil;
import java.awt.Color;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;

public class KillAura extends Module {
   private static final int MAX_ATTACK_COUNT = 20;
   private static KillAura instance;
   public Slider range = new Slider("Range", 3.0, 3.0, 8.0, 0.01);
   public Slider searchRangeOffset = new Slider("Discover Offset", 1.0, 1.0, 3.0, 0.01);
   public Slider minCps = new Slider("Min CPS", 8, 0, 20, 1);
   public Slider maxCps = new Slider("Max CPS", 10, 0, 20, 1);
   public Dropdown targetMode = new Dropdown("Target Mode", "Switch", "Switch", "Single", "Multi");
   public Slider switchDelay = new Slider("Switch delay", 500.0, 0.0, 1000.0, 10.0);
   public Dropdown rotationMode = new Dropdown("Rotation Mode", "Normal", "Normal", "Legit", "Better", "Smart", "None");
   public Dropdown targetPriority = new Dropdown("Sorted by", "Closest Distance", "Closest Distance", "Lowest Armor", "Lowest Health");
   public Switch quantizeRotation = new Switch("Fix Rotation", true);
   public Switch useAttackCooldown = new Switch("Attack Cooldown", false);
   public Switch waitForRod = new Switch("Check Auto FishRod", true);
   public Switch raycast = new Switch("RayCast", true);
   public Switch requireRaycastForRotation = new Switch("Rotation Only RayCast", true);
   public Switch rotationNoise = new Switch("Noise", false);
   public static final Switch keepSprint = new Switch("Keep Sprint", false);
   public final Switch autoDisable = new Switch("Auto Disable", false);
   public Dropdown targetMarker = new Dropdown("Mark Mode", "NurikZapen", "NurikZapen", "ThunderHack2", "Box", "None");
   public Switch blockingAnimation = new Switch("Blocking Animation", true);
   public final Switch healthColor = new Switch("Health Color", false);
   public final cc.polyfrost.oneconfig.config.options.impl.Color sideColor =
      new cc.polyfrost.oneconfig.config.options.impl.Color("Side Color", true, new OneColor(255, 10, 10, 70));
   public final cc.polyfrost.oneconfig.config.options.impl.Color lineColor =
      new cc.polyfrost.oneconfig.config.options.impl.Color("Line Color", true, new OneColor(255, 10, 10, 150));
   public static List<Entity> targetList = new ArrayList<>();
   private static final Map<Entity, Rotation> targetRotations = new HashMap<>();
   private final dev.southside.utils.misc.TimerUtil switchTimer = new dev.southside.utils.misc.TimerUtil();
   public static final TimerUtil attackTimer = new TimerUtil();
   private Rotation targetRotation = new Rotation(0.0F, 0.0F);
   private boolean attackReady;
   private boolean hasTarget;
   private boolean canKeepSprinting = true;
   public static boolean wasSprinting;
   private double currentCps;
   public static Entity target;
   private int targetIndex;

   public KillAura() {
      super(Category.Combat, "KillAura", "Automatically attacks entities", 82);
      instance = this;
   }

   @Override
   public int rotationPriority() {
      return 1;
   }

   @Override
   public void initPostRunnable() {
      super.initPostRunnable();
      this.hideIf(this.switchDelay.getLabel(), () -> !this.targetMode.getCurrentValue().equals("Switch"));
      this.hideIf(this.blockingAnimation.getLabel(), () -> !Southside.INSTANCE.getModuleManager().getModuleByClass(OldHitting.class).isEnabled());
      this.hideIf(this.healthColor.getLabel(), this::isBoxMarkerDisabled);
      this.hideIf(this.sideColor.getLabel(), this::isBoxMarkerDisabled);
      this.hideIf(this.lineColor.getLabel(), this::isBoxMarkerDisabled);
      this.hideIf(this.rotationNoise.getLabel(), () -> !this.rotationMode.getCurrentValue().equalsIgnoreCase("Normal"));
      this.linkMinMax(this.minCps, this.maxCps);
   }

   private boolean isBoxMarkerDisabled() {
      return !this.targetMarker.getCurrentValue().equalsIgnoreCase("Box");
   }

   private boolean isMultiTarget() {
      return this.targetMode.getCurrentValue().equalsIgnoreCase("Multi");
   }

   private boolean canRunCombat() {
      // GameplayState owns the one-time Auto Disable transition. Once enabled,
      // spectator detection must not override the user's choice every tick.
      return minecraftClient.player != null && minecraftClient.level != null
         && minecraftClient.gameMode != null && minecraftClient.player.isAlive();
   }

   private boolean isHoldingCrystal() {
      return minecraftClient.player != null
         && (minecraftClient.player.getMainHandItem().is(Items.END_CRYSTAL) || minecraftClient.player.getOffhandItem().is(Items.END_CRYSTAL));
   }

   @Override
   public void onEnable() {
      this.hasTarget = false;
      this.attackReady = false;
      targetList.clear();
      this.switchTimer.reset();
      target = null;
      this.canKeepSprinting = true;
      targetRotations.clear();
      this.targetIndex = 0;
      this.currentCps = this.nextCps();
      super.onEnable();
   }

   @Override
   public void onDisable() {
      this.clearCombatState();
   }

   public void clearCombatState() {
      this.attackReady = false;
      this.hasTarget = false;
      target = null;
      this.canKeepSprinting = true;
      targetRotations.clear();
      targetList.clear();
      this.targetIndex = 0;
   }

   @EventHandler(priority = -200)
   public void onPreInputTick(RotationAppliedEvent event) {
      if (!this.canRunCombat() || minecraftClient.screen != null
         || this.isHoldingCrystal() || target == null || !target.isAlive() || !minecraftClient.player.hasLineOfSight(target)) {
         return;
      }
      if (this.raycast.getValue() && !this.canAttackThroughRaycast(target) && !this.isMultiTarget()) {
         return;
      }
      if (minecraftClient.player.isUsingItem() || Southside.INSTANCE.getModuleManager().getModuleByClass(KBController.class).hasActiveRotation()) {
         return;
      }
      if (this.attackReady) {
         this.performScheduledAttack();
         this.attackReady = false;
      }
   }

   private void performScheduledAttack() {
      if (!this.canRunCombat() || minecraftClient.screen != null || minecraftClient.player.isUsingItem() || this.isHoldingCrystal()
         || minecraftClient.player.getMainHandItem().getItem() == Items.ENDER_PEARL) {
         return;
      }
      if (this.waitForRod.getValue() && Southside.INSTANCE.getModuleManager().getModuleByClass(AutoRod.class).rodThrown) {
         return;
      }
      if (this.useAttackCooldown.getValue() && minecraftClient.player.getAttackStrengthScale(0.0F) < 1.0F
         || target == null || !target.isAlive()) {
         return;
      }
      AutoTool autoTool = Southside.INSTANCE.getModuleManager().getModuleByClass(AutoTool.class);
      if (autoTool.isEnabled()) {
         autoTool.switchAutoWeapon();
      }
      if (attackTimer.hasPassed((long)(1000.0 / this.currentCps))) {
         this.currentCps = this.nextCps();
         if (this.isMultiTarget() && !targetRotations.isEmpty()) {
            targetRotations.forEach(this::attackWithRotation);
            attackTimer.reset();
            return;
         }
         if (keepSprint.getValue() && !this.canKeepSprinting && minecraftClient.player.isSprinting()
            && Velocity.pendingAttacks <= 0 && !Velocity.velocityHeld
            && (!minecraftClient.player.onGround() || !minecraftClient.options.keyJump.isDown())) {
            this.stopSprinting();
            return;
         }
         this.attackEntity(target);
         attackTimer.reset();
         wasSprinting = minecraftClient.player.wasSprinting;
      }
      if (Criticals.mode.getCurrentValue().equalsIgnoreCase("Packet") && Velocity.pendingAttacks <= 0
         && minecraftClient.player.getDeltaMovement().y < 0.0
         && Southside.INSTANCE.getModuleManager().getModuleByClass(Criticals.class).isEnabled() && !minecraftClient.player.onGround()) {
         this.stopSprinting();
      }
   }

   private double nextCps() {
      double minimum = this.minCps.getValue().intValue();
      double maximum = this.maxCps.getValue().intValue();
      return minimum < maximum ? minimum + (maximum - minimum) * RandomUtils.random.nextDouble() : minimum;
   }

   private void stopSprinting() {
      PlayerUtils.client.player.setSprinting(false);
      PlayerUtils.client.options.keySprint.setDown(false);
   }

   private void attackEntity(Entity candidate) {
      if (AttackCounter.instance.getAttackCount() < MAX_ATTACK_COUNT) {
         minecraftClient.gameMode.attack(minecraftClient.player, candidate);
         minecraftClient.player.swing(InteractionHand.MAIN_HAND);
         AttackCounter.instance.recordAttack();
      }
      this.canKeepSprinting = false;
   }

   private void attackWithRotation(Entity candidate, Rotation rotation) {
      PacketUtils.switchRotationAndUseItem(rotation);
      this.attackEntity(candidate);
   }

   @EventHandler(priority = -100)
   public void onUpdate(RotationEvent event) {
      EntityEffectRenderer.updateAnimation();
      this.hasTarget = target != null;
      this.attackReady = false;
      if (!this.canRunCombat()) {
         this.clearCombatState();
         return;
      }
      if (this.isHoldingCrystal()) {
         this.clearTargetForCrystal();
         return;
      }
      this.findTargets();
      if (targetList.isEmpty()) {
         this.hasTarget = false;
         return;
      }
      this.updateCurrentTarget();
      this.hasTarget = target != null;
      Stealer stealer = Southside.INSTANCE.getModuleManager().getModuleByClass(Stealer.class);
      if (stealer != null && stealer.isEnabled()) {
         stealer.interruptForCombat();
      }
      if (target != null && target.isAlive() && minecraftClient.player.hasLineOfSight(target)) {
         this.updateTargetRotation();
         this.attackReady = true;
      }
   }

   private void updateTargetRotation() {
      if (this.isMultiTarget()) {
         if (!targetRotations.isEmpty()) {
            this.targetRotation = targetRotations.get(target);
            if (this.targetRotation != null) {
               RotationUtils.rotationList.add(new Pair<>(this.targetRotation, this.rotationPriority()));
            }
         }
         return;
      }
      Rotation rotation = switch (this.rotationMode.getCurrentValue()) {
         case "Normal" -> RotationUtils.getRotationByVector(minecraftClient.player.getEyePosition(),
            RayBoxIntersection.clampToBox(minecraftClient.player.getEyePosition(), target.getBoundingBox()), this.rotationNoise.getValue());
         case "Legit" -> RotationUtils.getRotationToEntityInRange(target, this.range.getValue().doubleValue(), 0.0, 1.0F);
         case "Better" -> RotationUtils.findVisibleRotationToEntity(RotationUtils.client.player, target, this.range.getValue().doubleValue());
         case "Smart" -> AimRotationUtil.toRotation(AimRotationUtil.findBestRotation(
            minecraftClient.player, target, minecraftClient.getDeltaTracker().getGameTimeDeltaPartialTick(false)));
         default -> null;
      };
      if (this.quantizeRotation.getValue() && rotation != null) {
         float sensitivity = minecraftClient.options.sensitivity().get().floatValue();
         float factor = sensitivity * 0.6F + 0.2F;
         float step = factor * factor * factor * 1.2F;
         rotation.yaw -= rotation.yaw % step;
         rotation.pitch -= rotation.pitch % step;
      }
      this.targetRotation = rotation;
      if (rotation == null) {
         return;
      }
      if (this.requireRaycastForRotation.getValue()
         && !ClientRayTraceUtil.overBox(rotation.yaw, rotation.pitch, this.range.getValue().floatValue(), target.getBoundingBox())) {
         return;
      }
      RotationUtils.rotationList.add(new Pair<>(rotation, this.rotationPriority()));
   }

   private void findTargets() {
      targetList.clear();
      targetRotations.clear();
      if (!Southside.INSTANCE.getModuleManager().getModuleByClass(Scaffold.class).isEnabled() && !NoSlow.holding) {
         for (Entity candidate : minecraftClient.level.entitiesForRendering()) {
            if (TargetFilter.isValidTarget(candidate)
               && this.distanceToTargetBox(candidate) <= this.range.getValue().doubleValue() + this.searchRangeOffset.getValue().doubleValue()) {
               targetList.add(candidate);
               if (this.isMultiTarget()) {
                  Rotation rotation = AimRotationUtil.toRotation(AimRotationUtil.findBestRotation(
                     minecraftClient.player, candidate, minecraftClient.getDeltaTracker().getGameTimeDeltaPartialTick(false)));
                  if (ClientRayTraceUtil.overBox(rotation.yaw, rotation.pitch, this.range.getValue().doubleValue(), candidate.getBoundingBox())) {
                     targetRotations.put(candidate, rotation);
                  }
               }
            }
         }
      }
      if (targetList.isEmpty()) {
         target = null;
         this.canKeepSprinting = true;
         targetRotations.clear();
      } else {
         targetList.sort(Comparator.comparingDouble(this::getSortValue));
      }
   }

   private double distanceToTargetBox(Entity candidate) {
      return RayBoxIntersection.clampToBox(minecraftClient.player.getEyePosition(), candidate.getBoundingBox()).distanceTo(minecraftClient.player.getEyePosition());
   }

   private double getSortValue(Entity candidate) {
      if (minecraftClient.player == null || !(candidate instanceof LivingEntity living)) {
         return Double.MAX_VALUE;
      }
      return switch (this.targetPriority.getCurrentValue()) {
         case "Lowest Health" -> (double)living.getHealth();
         case "Lowest Armor" -> (double)living.getArmorValue();
         default -> (double)minecraftClient.player.distanceTo(candidate);
      };
   }

   private void updateCurrentTarget() {
      if (targetList.isEmpty()) {
         return;
      }
      if (this.targetIndex >= targetList.size()) {
         this.targetIndex = 0;
      }
      target = this.distanceToTargetBox(targetList.get(this.targetIndex)) <= this.range.getValue().doubleValue()
         ? targetList.get(this.targetIndex) : targetList.getFirst();
      if (targetList.size() > 1 && this.targetMode.getCurrentValue().equals("Switch") && this.switchTimer.hasElapsed(this.switchDelay.getValue().doubleValue())) {
         this.targetIndex++;
         this.switchTimer.reset();
      }
      if (targetList.size() > 1 && this.targetMode.getCurrentValue().equals("Single")
         && (this.distanceToTargetBox(target) > this.range.getValue().doubleValue() + this.searchRangeOffset.getValue().doubleValue() || !target.isAlive())) {
         this.targetIndex++;
      }
   }

   public boolean canAttackThroughRaycast(Entity candidate) {
      if (candidate == null) {
         return false;
      }
      Rotation rotation = RotationUtils.getRotationSafely();
      return ClientRayTraceUtil.overBox(rotation.yaw, rotation.pitch, this.range.asDouble(), candidate.getBoundingBox()) && minecraftClient.screen == null;
   }

   @EventHandler
   public void onPlayerTick(PlayerTickEvent event) {
      this.setSuffix(this.targetMode.getCurrentValue());
   }

   @EventHandler
   public void onTick(TickEvent event) {
      if (minecraftClient.player == null || minecraftClient.level == null) {
         return;
      }
      if (this.isHoldingCrystal()) {
         this.clearTargetForCrystal();
      }
   }

   private void clearTargetForCrystal() {
      target = null;
      this.canKeepSprinting = true;
      targetRotations.clear();
      targetList.clear();
      this.hasTarget = false;
      this.attackReady = false;
   }

   public boolean hasCombatTarget() {
      return this.isEnabled() && this.canRunCombat() && target != null && target.isAlive()
         && this.distanceToTargetBox(target) <= this.range.asDouble()
         && minecraftClient.player.hasLineOfSight(target);
   }

   public static boolean isBlockingAnimationActive() {
      return instance.isEnabled() && instance.hasTarget && instance.blockingAnimation.getValue();
   }

   @EventHandler
   public void onRender3D(Render3DEvent event) {
      Entity renderedTarget = target;
      if (!(renderedTarget instanceof LivingEntity living)) {
         return;
      }
      Color targetHealthColor = ColorUtil.getHealthColor(living.getHealth(), 20.0F);
      double motionX = renderedTarget.getX() - renderedTarget.xo;
      double motionY = renderedTarget.getY() - renderedTarget.yo;
      double motionZ = renderedTarget.getZ() - renderedTarget.zo;
      float tickDelta = event.tickDelta;
      switch (this.targetMarker.getCurrentValue()) {
         case "NurikZapen" -> {
            WorldRenderBatch.end();
            EntityEffectRenderer.renderCaptureMarker(renderedTarget);
            WorldRenderBatch.begin(event.getMatrixStack());
         }
         case "ThunderHack2" -> {
            WorldRenderBatch.end();
            EntityEffectRenderer.renderFireflySwirl(14, 8, 1.8F, 3.0F, renderedTarget);
            WorldRenderBatch.begin(event.getMatrixStack());
         }
         case "Box" -> {
            AABB bounds = renderedTarget.getBoundingBox().inflate(0.1, 0.2, 0.1)
               .move(-motionX + motionX * (double)tickDelta, -motionY + motionY * (double)tickDelta, -motionZ + motionZ * (double)tickDelta);
            Color fill = this.healthColor.getValue()
               ? new Color(targetHealthColor.getRed(), targetHealthColor.getGreen(), targetHealthColor.getBlue(), 50) : this.sideColor.getValue().toJavaColor();
            Color outline = this.healthColor.getValue()
               ? new Color(targetHealthColor.getRed(), targetHealthColor.getGreen(), targetHealthColor.getBlue(), 90) : this.lineColor.getValue().toJavaColor();
            Render3D.quadBatch.addBoxFaces(bounds, fill);
            Render3D.lineBatch.addBoxEdges(bounds, outline);
         }
         default -> { }
      }
   }
}
