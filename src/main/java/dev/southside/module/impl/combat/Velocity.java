package dev.southside.module.impl.combat;

import cc.polyfrost.oneconfig.config.options.impl.Slider;
import cc.polyfrost.oneconfig.config.options.impl.Switch;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import dev.southside.Southside;
import dev.southside.event.PacketDirection;
import dev.southside.event.events.ItemUseEvent;
import dev.southside.event.events.MovementInputEvent;
import dev.southside.event.events.PacketEvent;
import dev.southside.event.events.Render2DEvent;
import dev.southside.event.events.RotationAppliedEvent;
import dev.southside.event.events.RotationEvent;
import dev.southside.event.events.SetWorldEvent;
import dev.southside.manager.ServerPacketManager;
import dev.southside.manager.GameplayState;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.module.impl.misc.AutoGApple;
import dev.southside.module.impl.movement.NoSlow;
import dev.southside.orbit.EventHandler;
import dev.southside.utils.AttackCounter;
import dev.southside.utils.combat.TargetFilter;
import dev.southside.utils.math.RayBoxIntersection;
import dev.southside.utils.misc.Pair;
import dev.southside.utils.network.PacketUtils;
import dev.southside.utils.player.MovementUtils;
import dev.southside.utils.player.PlayerUtils;
import dev.southside.utils.raytrace.ClientRayTraceUtil;
import dev.southside.utils.rotation.RotationUtils;
import dev.southside.utils.types.Rotation;
import java.awt.Color;
import java.util.concurrent.LinkedBlockingQueue;
import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ServerboundKeepAlivePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.network.protocol.game.ServerboundSwingPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class Velocity extends Module {
   public final Switch debug = new Switch("Debug", false);
   public final Switch debugFails = new Switch("Debug Fails", false);
   public final Switch showDelayHud = new Switch("Delay HUD", false);
   public final Switch fireballCooldown = new Switch("Fireball Cooldown", true);
   public final Switch modernCombat = new Switch("1.9+", false);
   public final Switch partialReplay = new Switch("Test Mode", true);
   public final Switch waitForGround = new Switch("Delay Till Ground", false);
   public final Slider targetHorizontalSpeed = new Slider("Target Motion", 0.15, 0.05, 0.5, 0.05);
   public final Switch multiTarget = new Switch("Multi Target", true);
   public final Slider releaseDistance = new Slider("Release Distance", 1.6, 0.1, 3.0, 0.1);
   public static boolean velocityHeld;
   public static int pendingAttacks;
   private int fireballCooldownTicks;
   private Entity reductionTarget;
   private ClientboundSetEntityMotionPacket heldVelocityPacket;

   public Velocity() {
      super(Category.Combat, "Velocity", "Reduce KnockBack");
   }

   @Override
   public void onEnable() {
      this.resetHeldVelocity();
   }

   @Override
   public void onDisable() {
      this.resetHeldVelocity();
   }

   @Override
   public void reset() {
      this.resetHeldVelocity();
   }

   private void resetHeldVelocity() {
      boolean wasHeld = velocityHeld;
      this.reductionTarget = null;
      velocityHeld = false;
      pendingAttacks = 0;
      this.heldVelocityPacket = null;
      if (wasHeld && !NoSlow.holding) {
         ServerPacketManager.reset(false);
      }
   }

   @EventHandler
   public void onSetWorld(SetWorldEvent event) {
      this.reductionTarget = null;
      this.fireballCooldownTicks = 0;
      velocityHeld = false;
      pendingAttacks = 0;
      this.heldVelocityPacket = null;
   }

   private boolean isReadyToReduce() {
      return minecraftClient.player != null && !minecraftClient.player.isUsingItem() && minecraftClient.player.isSprinting()
         && (minecraftClient.player.onGround() || !this.waitForGround.getValue());
   }

   @EventHandler
   public void onPreInputTick(RotationAppliedEvent event) {
      if (!GameplayState.canAct() || this.fireballCooldownTicks > 0) {
         return;
      }
      if (velocityHeld && ServerPacketManager.deSyncing && this.isReadyToReduce()) {
         Entity target = this.resolveAuraTarget();
         if (target != null && RayBoxIntersection.clampToBox(minecraftClient.player.getEyePosition(), KillAura.target.getBoundingBox())
            .distanceTo(minecraftClient.player.getEyePosition()) <= this.releaseDistance.getValue().doubleValue()) {
            this.synchronizeHeldVelocity(true);
         }
      }
      if (pendingAttacks > 0) {
         pendingAttacks--;
         if (this.modernCombat.getValue()) {
            this.performModernReduction();
         } else {
            this.performLegacyReduction();
         }
      }
   }

   private Entity resolveAuraTarget() {
      if (KillAura.target == null) {
         return null;
      }
      if (!Southside.INSTANCE.getModuleManager().getModuleByClass(KillAura.class).canAttackThroughRaycast(KillAura.target)) {
         Vec3 eyePosition = ClientRayTraceUtil.eyePos;
         Vec3 closestPoint = RayBoxIntersection.clampToBox(ClientRayTraceUtil.eyePos, KillAura.target.getBoundingBox());
         Vec3 offset = closestPoint.subtract(eyePosition);
         double horizontalDistance = Mth.length(offset.x, offset.z);
         float yaw = (float)(Mth.atan2(offset.z, offset.x) * (180.0 / Math.PI)) - 90.0F;
         float pitch = (float)(-(Mth.atan2(offset.y, horizontalDistance) * (180.0 / Math.PI)));
         Rotation rotation = new Rotation(yaw, pitch);
         if (!ClientRayTraceUtil.overBox(rotation.yaw, rotation.pitch, 3.0, KillAura.target.getBoundingBox())) {
            return null;
         }
         RotationUtils.rotation = new Rotation(rotation.yaw, rotation.pitch, rotation.targetPosition, rotation.sourcePosition);
      }
      return KillAura.target;
   }

   private void synchronizeHeldVelocity(boolean stopAfterVelocity) {
      if (this.partialReplay.getValue()) {
         this.replayRetainingHold(stopAfterVelocity);
      } else {
         ServerPacketManager.reset(false);
      }
      velocityHeld = false;
      this.heldVelocityPacket = null;
      if (minecraftClient.player == null) {
         pendingAttacks = 0;
         return;
      }
      double speed = new Vec3(minecraftClient.player.getDeltaMovement().x(), 0.0, minecraftClient.player.getDeltaMovement().z()).length();
      pendingAttacks = this.calculateRequiredAttacks(speed);
      this.debugInfo("Sync, ticks used: 0 calculated attacks: " + pendingAttacks + ".");
   }

   private int calculateRequiredAttacks(double speed) {
      if (speed < this.targetHorizontalSpeed.getValue().doubleValue()) {
         return 0;
      }
      for (int attacks = 1; attacks <= 8; attacks++) {
         speed *= 0.6;
         if (speed < this.targetHorizontalSpeed.getValue().doubleValue()) {
            return attacks;
         }
      }
      return 9;
   }

   private void replayRetainingHold(boolean stopAfterVelocity) {
      if (ServerPacketManager.client.getConnection() == null) {
         ServerPacketManager.releaseAll();
         return;
      }
      boolean velocityApplied = false;
      while (true) {
         LinkedBlockingQueue<Object> queue = ServerPacketManager.packetQueue;
         Packet<?> packet;
         synchronized (queue) {
            Object queued = ServerPacketManager.packetQueue.poll();
            if (queued instanceof Packet<?> queuedPacket) {
               packet = queuedPacket;
            } else if (queued instanceof Runnable action) {
               action.run();
               continue;
            } else {
               ServerPacketManager.deSyncTick = 0;
               break;
            }
         }
         if (packet instanceof ServerboundKeepAlivePacket) {
            ServerPacketManager.deSyncTick = Math.max(0, ServerPacketManager.deSyncTick - 1);
            if (velocityApplied) {
               break;
            }
         } else {
            MovementUtils.onPacketReceived(packet);
            try {
               ServerPacketManager.applyQueuedPacket(packet);
            } catch (Exception exception) {
               Southside.LOGGER.error("Unexpected error in Velocity", exception);
            }
            if (stopAfterVelocity && packet.equals(this.heldVelocityPacket)) {
               velocityApplied = true;
            }
         }
      }
   }

   private void finishPacketReplay() {
      if (pendingAttacks == 0 && this.partialReplay.getValue() && !velocityHeld) {
         this.debugInfo("Hit complete.");
         ServerPacketManager.reset(false);
      }
   }

   private void performModernReduction() {
      if (minecraftClient.player.getAttackStrengthScale(0.0F) < 1.0F) {
         pendingAttacks = 1;
         return;
      }
      this.finishPacketReplay();
      if (this.reductionTarget == null) {
         this.reductionTarget = this.resolveAuraTarget();
      }
      if (this.reductionTarget == null) {
         this.reportMissingTarget();
         return;
      }
      PacketUtils.sendPacket(ServerboundInteractPacket.createAttackPacket(this.reductionTarget, false));
      PacketUtils.sendPacket(new ServerboundSwingPacket(InteractionHand.MAIN_HAND));
      minecraftClient.player.setDeltaMovement(minecraftClient.player.getDeltaMovement().multiply(0.6, 1.0, 0.6));
      AttackCounter.instance.recordAttack();
      KillAura.attackTimer.reset();
      this.debugInfo("1.9+ Reduced!");
      this.reductionTarget = null;
   }

   private void performLegacyReduction() {
      this.finishPacketReplay();
      if (this.reductionTarget == null) {
         this.reductionTarget = this.resolveAuraTarget();
      }
      if (this.reductionTarget != null) {
         if (minecraftClient.player.isSprinting()) {
            PacketUtils.sendPacket(ServerboundInteractPacket.createAttackPacket(this.reductionTarget, minecraftClient.player.isShiftKeyDown()));
            minecraftClient.player.setDeltaMovement(minecraftClient.player.getDeltaMovement().multiply(0.6, 1.0, 0.6));
            minecraftClient.player.swing(InteractionHand.MAIN_HAND);
            AttackCounter.instance.recordAttack();
            KillAura.attackTimer.reset();
            KillAura.wasSprinting = minecraftClient.player.wasSprinting;
            this.debugInfo("Reduce.");
         } else if (this.debugFails.getValue()) {
            this.sendChatCaution("not sprinting.");
         }
         this.reductionTarget = null;
      } else {
         this.reportMissingTarget();
      }
   }

   private void reportMissingTarget() {
      if (!this.debugFails.getValue()) {
         return;
      }
      if (KillAura.target == null) {
         this.sendChatCaution("raytrace failed. no target.");
      } else {
         double distance = RayBoxIntersection.clampToBox(ClientRayTraceUtil.eyePos, KillAura.target.getBoundingBox()).distanceTo(ClientRayTraceUtil.eyePos);
         this.sendChatCaution("raytrace failed. dist: " + distance);
      }
   }

   @EventHandler(priority = -200)
   public void onUpdate(RotationEvent event) {
      if (!GameplayState.canAct()) {
         this.resetHeldVelocity();
         return;
      }
      if (this.fireballCooldownTicks > 0) {
         this.fireballCooldownTicks--;
         this.resetHeldVelocity();
         return;
      }
      if (velocityHeld) {
         if (!ServerPacketManager.deSyncing) {
            this.resetHeldVelocity();
            this.debugCaution("Reset, reason: not desyncing.");
         } else {
            if (KillAura.target == null) {
               this.resetHeldVelocity();
               this.debugCaution("Reset, reason: aura no target.");
               return;
            }
            if ((this.isReadyToReduce() || this.multiTarget.getValue() && KillAura.targetList.size() > 1) && this.selectNearbyTarget()) {
               this.synchronizeHeldVelocity(false);
            }
         }
      }
      if (velocityHeld && pendingAttacks > 0) {
         minecraftClient.options.keySprint.setDown(true);
      }
   }

   private boolean selectNearbyTarget() {
      if (KillAura.target == null || minecraftClient.level == null) {
         return false;
      }
      for (Entity entity : minecraftClient.level.entitiesForRendering()) {
         if (entity instanceof Player player) {
            AABB bounds = entity.dimensions.makeBoundingBox(player.position());
            if (TargetFilter.isValidTarget(entity) && RayBoxIntersection.clampToBox(minecraftClient.player.getEyePosition(), bounds)
               .distanceTo(minecraftClient.player.getEyePosition()) <= this.releaseDistance.getValue().doubleValue()) {
               Vec3 closestPoint = RayBoxIntersection.clampToBox(ClientRayTraceUtil.eyePos, bounds);
               Rotation rotation = RotationUtils.getPlayerRotationToPoint(closestPoint);
               if (ClientRayTraceUtil.overBox(rotation.yaw, rotation.pitch, 3.0, bounds)) {
                  KillAura.targetList.add(entity);
                  KillAura.target = entity;
                  RotationUtils.rotationList.add(new Pair<>(rotation, 2));
                  return true;
               }
            }
         }
      }
      return false;
   }

   @EventHandler
   public void onKeyboardInputTick(MovementInputEvent event) {
      if (!GameplayState.canAct()) return;
      if (minecraftClient.screen == null && (velocityHeld && ServerPacketManager.deSyncing || pendingAttacks > 0)) {
         event.setModified(true);
         event.setForward(true);
         event.setRight(false);
         event.setLeft(false);
         event.setBackward(false);
         event.setSprint(true);
      }
      if (pendingAttacks > 0) {
         event.setJump(false);
      }
      if (velocityHeld && ServerPacketManager.deSyncing && Criticals.mode.getCurrentValue().equalsIgnoreCase("Packet")
         && pendingAttacks <= 0 && PlayerUtils.onGroundTicks <= 1
         && Southside.INSTANCE.getModuleManager().getModuleByClass(Criticals.class).isEnabled() && KillAura.target != null
         && Southside.INSTANCE.getModuleManager().getModuleByClass(KillAura.class).canAttackThroughRaycast(KillAura.target)) {
         event.setJump(false);
      }
   }

   @EventHandler(priority = -200)
   public void onItemUse(ItemUseEvent event) {
      if (this.fireballCooldown.getValue() && !event.isCancelled() && minecraftClient.player != null
         && (minecraftClient.player.getOffhandItem().getItem().equals(Items.FIRE_CHARGE) || minecraftClient.player.getMainHandItem().getItem().equals(Items.FIRE_CHARGE))) {
         this.fireballCooldownTicks = 10;
      }
   }

   @EventHandler
   public void onPacket(PacketEvent event) {
      if (!GameplayState.canAct() || event.getDirection().equals(PacketDirection.SEND)) {
         return;
      }
      BedAura bedAura = Southside.INSTANCE.getModuleManager().getModuleByClass(BedAura.class);
      if (bedAura != null && bedAura.isDelayingVelocity()) {
         return;
      }
      Packet<?> packet = event.getPacket();
      if (packet instanceof ClientboundSetEntityMotionPacket velocity && velocity.getId() == minecraftClient.player.getId() && this.fireballCooldownTicks <= 0) {
         boolean shouldHold = Southside.INSTANCE.getModuleManager().getModuleByClass(KillAura.class).isEnabled() && !AutoGApple.appleUsed
            && new Vec3(velocity.getMovement().x, 0.0, velocity.getMovement().z).length() >= this.targetHorizontalSpeed.asDouble();
         if (shouldHold && !NoSlow.holding) {
            velocityHeld = true;
            this.heldVelocityPacket = velocity;
            if (!ServerPacketManager.deSyncing) {
               ServerPacketManager.setup();
            }
         }
      }
      if (packet instanceof ClientboundPlayerPositionPacket && velocityHeld) {
         this.debugCaution("Flag Detected");
         this.fireballCooldownTicks = 2;
      }
   }

   private void debugInfo(String message) {
      if (this.debug.getValue()) {
         this.sendChatInfo(message);
      }
   }

   private void debugCaution(String message) {
      if (this.debug.getValue()) {
         this.sendChatCaution(message);
      }
   }

   @EventHandler
   public void onGameRendererRender(Render2DEvent event) {
      if (this.showDelayHud.getValue() && velocityHeld && ServerPacketManager.deSyncing) {
         NanoVGHelper renderer = NanoVGHelper.INSTANCE;
         renderer.setupAndDraw(true, context -> renderDelayHud(renderer, context));
      }
   }

   private static void renderDelayHud(NanoVGHelper renderer, long context) {
      String text = "Delaying SPacket Ticks: " + ServerPacketManager.deSyncTick;
      float textWidth = renderer.getTextWidth(context, text, 8.0F, Fonts.REGULAR);
      float x = ((float)minecraftClient.getWindow().getGuiScaledWidth() - textWidth) / 2.0F;
      float y = (float)minecraftClient.getWindow().getGuiScaledHeight() / 2.0F + 50.0F;
      renderer.drawTextWithFormatting(context, text, x, y, Color.WHITE.getRGB(), 8.0F, Fonts.REGULAR);
   }
}
