package dev.southside.module.impl.combat;

import cc.polyfrost.oneconfig.config.options.impl.Slider;
import dev.southside.Southside;
import dev.southside.orbit.EventHandler;
import dev.southside.event.events.PacketEvent;
import dev.southside.event.events.RotationEvent;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.module.impl.movement.StrafeFix;
import dev.southside.module.impl.world.Scaffold;
import dev.southside.utils.misc.Pair;
import dev.southside.utils.TimerUtil;
import dev.southside.utils.combat.TargetFilter;
import dev.southside.utils.types.Rotation;
import dev.southside.utils.rotation.RotationUtils;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;

public class AutoRod extends Module {
   private static final double ROD_SPEED = 1.5;
   private static final double ROD_GRAVITY = 0.03;
   private static final int NO_ROD_SLOT = -1;
   private static final int OFFHAND_SLOT = -2;
   public final Slider delay = new Slider("Delay", 500, 100, 1000, 10);
   public final Slider minRange = new Slider("MinRange", 3.5, 3, 20, 0.1);
   public final Slider maxRange = new Slider("MaxRange", 12, 3, 20, 0.1);
   public final Slider fov = new Slider("Fov", 180.0F, 0.0F, 180.0F, 1.0F);
   public final Slider predictTicks = new Slider("Predict Ticks", 2, 0, 5, 1);
   public final Slider keepTime = new Slider("KeepTime", 500, 100, 2000, 10);
   private Rotation targetRotation;
   private final TimerUtil rodTimer = new TimerUtil();
   public boolean rodThrown;
   private long retractAt;
   private int previousSlot = -1;
   private InteractionHand rodHand;
   private Player target;
   private boolean castPending;

   public AutoRod() {
      super(Category.Combat, "AutoRod", "Automatically uses fishing rods");
   }

   @Override
   public void initPostRunnable() {
      this.linkMinMax(this.minRange, this.maxRange);
   }

   @Override
   public void onEnable() {
      this.rodTimer.reset();
      this.targetRotation = null;
      this.rodHand = null;
      this.target = null;
      this.castPending = false;
      this.rodThrown = false;
   }

   @EventHandler
   public void onPacket(PacketEvent event) {
      if (event.getPacket() instanceof ServerboundInteractPacket) {
         this.cancelPendingCast();
      } else if (event.getPacket() instanceof ServerboundUseItemPacket packet) {
         ItemStack stack = packet.getHand() == InteractionHand.MAIN_HAND
            ? minecraftClient.player.getMainHandItem() : minecraftClient.player.getOffhandItem();
         if (!(stack.getItem() instanceof FishingRodItem)) {
            this.cancelPendingCast();
         }
      } else if (event.getPacket() instanceof ServerboundPlayerActionPacket packet && packet.getAction() == Action.START_DESTROY_BLOCK) {
         this.cancelPendingCast();
      }
   }

   private void cancelPendingCast() {
      this.castPending = false;
      this.targetRotation = null;
   }

   @EventHandler
   public void onUpdate(RotationEvent event) {
      if (Minecraft.getInstance() == null || Minecraft.getInstance().player == null || Minecraft.getInstance().level == null
         || minecraftClient.screen != null || minecraftClient.player.isUsingItem()
         || Southside.INSTANCE.getModuleManager().getModuleByClass(Scaffold.class).isEnabled()) {
         return;
      }
      long now = System.currentTimeMillis();
      if (this.rodThrown) {
         if (this.target != null && minecraftClient.player.position().distanceTo(this.target.position()) < this.minRange.getValue().floatValue()
            || now >= this.retractAt) {
            this.retractRod();
         }
      } else if (this.castPending) {
         this.castRod();
      } else {
         this.prepareCast(now);
      }
   }

   private void retractRod() {
      minecraftClient.gameMode.useItem(minecraftClient.player, this.rodHand);
      if (this.previousSlot != -1) {
         minecraftClient.player.getInventory().setSelectedSlot(this.previousSlot);
         this.previousSlot = -1;
      }
      this.rodThrown = false;
      this.cancelPendingCast();
      this.rodHand = null;
      this.target = null;
   }

   private void castRod() {
      int rodSlot = this.findRodSlot();
      if (rodSlot == NO_ROD_SLOT) {
         this.castPending = false;
         return;
      }
      InteractionHand hand = rodSlot == OFFHAND_SLOT ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
      this.rodHand = hand;
      if (rodSlot != OFFHAND_SLOT) {
         this.previousSlot = minecraftClient.player.getInventory().getSelectedSlot();
         minecraftClient.player.getInventory().setSelectedSlot(rodSlot);
      }
      minecraftClient.gameMode.useItem(minecraftClient.player, hand);
      this.rodThrown = true;
      this.cancelPendingCast();
   }

   private int findRodSlot() {
      if (minecraftClient.player == null) {
         return NO_ROD_SLOT;
      }
      ItemStack offhand = minecraftClient.player.getOffhandItem();
      if (!offhand.isEmpty() && offhand.getItem() instanceof FishingRodItem) {
         return OFFHAND_SLOT;
      }
      for (int slot = 0; slot < 9; slot++) {
         ItemStack stack = minecraftClient.player.getInventory().getItem(slot);
         if (!stack.isEmpty() && stack.getItem() instanceof FishingRodItem) {
            return slot;
         }
      }
      return NO_ROD_SLOT;
   }

   private void prepareCast(long now) {
      if (!this.rodTimer.hasPassed(this.delay.getValue().intValue())) {
         return;
      }
      List<Entity> candidates = KillAura.target != null
         ? KillAura.targetList
         : TargetFilter.getTargetsInRange(this.minRange.getValue().floatValue(), this.maxRange.getValue().floatValue());
      List<Entity> visibleTargets = candidates.stream().filter(this::isWithinFov).toList();
      if (visibleTargets.isEmpty() || this.findRodSlot() == NO_ROD_SLOT) {
         return;
      }
      if (!(visibleTargets.get(0) instanceof Player player)) {
         return;
      }
      this.rodTimer.reset();
      double predictionDuration = this.keepTime.getValue().doubleValue() / 50.0;
      this.retractAt = now + this.keepTime.getValue().intValue();
      this.target = player;
      Vec3 predictedPosition = this.predictTargetPosition(player, predictionDuration);
      if (predictedPosition == null || this.isThrowPathBlocked(predictedPosition, predictionDuration)) {
         return;
      }
      this.targetRotation = RotationUtils.getPlayerRotationToPoint(predictedPosition);
      RotationUtils.rotationList.add(new Pair<>(this.targetRotation, 0));
      RotationUtils.strafeFixMode = Southside.INSTANCE.getModuleManager().getModuleByClass(StrafeFix.class).resolveMoveFixMode();
      this.castPending = true;
   }

   private Vec3 predictTargetPosition(Entity entity, double ticks) {
      if (minecraftClient.level == null) {
         return null;
      }
      Vec3 velocity = entity.position().subtract(entity.xo, entity.yo, entity.zo);
      double x = entity.getX() + velocity.x * ticks;
      double y = entity.getY() + velocity.y * ticks;
      double z = entity.getZ() + velocity.z * ticks;
      return new Vec3(x, y + (double)entity.getEyeHeight(), z);
   }

   private boolean isThrowPathBlocked(Vec3 targetPosition, double ticks) {
      if (minecraftClient.player == null || minecraftClient.level == null) {
         return true;
      }
      List<Vec3> path = this.traceThrowPath(targetPosition, ticks);
      for (int index = 0; index < path.size() - 1; index++) {
         BlockHitResult hit = minecraftClient.level.clip(
            new ClipContext(path.get(index), path.get(index + 1), Block.COLLIDER, Fluid.NONE, minecraftClient.player)
         );
         if (hit.getType() == Type.BLOCK) {
            BlockPos pos = hit.getBlockPos();
            if (!minecraftClient.level.getBlockState(pos).isAir()
               && !minecraftClient.level.getBlockState(pos).getCollisionShape(minecraftClient.level, pos).isEmpty()) {
               return true;
            }
         }
      }
      return false;
   }

   public boolean isWithinFov(Entity entity) {
      float maxAngle = this.fov.getValue().floatValue();
      return RotationUtils.getAngleDifferenceToEntity(entity) <= maxAngle;
   }

   public double getPredictScale(Entity entity) {
      double distance = entity.position().distanceTo(minecraftClient.player.position());
      return Math.max(distance / 8.0, 1.0);
   }

   public List<Vec3> traceThrowPath(Vec3 targetPosition, double ticks) {
      if (minecraftClient.player == null) {
         return List.of();
      }
      List<Vec3> path = new ArrayList<>();
      Vec3 origin = new Vec3(minecraftClient.player.getX(), minecraftClient.player.getEyeY(), minecraftClient.player.getZ());
      Vec3 direction = targetPosition.subtract(origin).normalize();
      Vec3 velocity = direction.scale(ROD_SPEED);
      Vec3 position = origin;
      path.add(origin);
      int steps = (int)Math.ceil(ticks);
      for (int tick = 0; tick < steps; tick++) {
         position = position.add(velocity);
         velocity = velocity.add(0.0, -ROD_GRAVITY, 0.0);
         path.add(position);
      }
      return path;
   }
}
