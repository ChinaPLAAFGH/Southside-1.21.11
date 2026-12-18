package dev.southside.module.impl.combat;

import cc.polyfrost.oneconfig.config.options.impl.Slider;
import cc.polyfrost.oneconfig.config.options.impl.Switch;
import dev.southside.orbit.EventHandler;
import dev.southside.event.events.TickEvent;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.utils.AttackCounter;
import dev.southside.utils.math.RandomUtils;
import dev.southside.utils.TimerUtil;
import dev.southside.mixininterfaces.IMinecraftClient;
import dev.southside.utils.rotation.RotationUtils;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;

public class TriggerBot extends Module {
   public Slider minCps = new Slider("Min CPS", 8, 0, 20, 1);
   public Slider maxCps = new Slider("Max CPS", 10, 0, 20, 1);
   public final Switch useAttackCooldown = new Switch("Attack 1.9+", false);
   private static final TimerUtil ATTACK_TIMER = new TimerUtil();
   private static Entity target;
   private long attackDelay = 100L;

   public TriggerBot() {
      super(Category.Combat, "TriggerBot");
   }

   @EventHandler
   public void onTick(TickEvent event) {
      if (minecraftClient.player == null || minecraftClient.level == null || minecraftClient.gameMode == null) {
         return;
      }
      if (minecraftClient.hitResult instanceof EntityHitResult hit && hit.getType().equals(Type.ENTITY)) {
         target = hit.getEntity();
      }
      if (!(target instanceof LivingEntity livingTarget) || !this.canAttackTarget(livingTarget) || !ATTACK_TIMER.hasPassed(this.attackDelay)) {
         return;
      }
      if (!this.useAttackCooldown.getValue() || (double)minecraftClient.player.getAttackStrengthScale(0.0F) >= 1.0) {
         ((IMinecraftClient)minecraftClient).attack();
         AttackCounter.instance.recordAttack();
      }
      this.updateAttackDelay();
   }

   private void updateAttackDelay() {
      double minimum = this.minCps.getValue().intValue();
      double maximum = this.maxCps.getValue().intValue();
      double clicksPerSecond = minimum != maximum && !(maximum - minimum <= 0.0)
         ? minimum + (maximum - minimum) * RandomUtils.random.nextDouble()
         : minimum;
      this.attackDelay = (long)(1000.0 / clicksPerSecond);
   }

   public boolean canAttackTarget(LivingEntity entity) {
      if (minecraftClient.player == null || minecraftClient.level == null || entity == null || minecraftClient.player.isUsingItem()) {
         return false;
      }
      if (cameraDistanceToBounds(entity) > 5.0F) {
         return false;
      }
      return this.distanceToHitbox(entity) <= 3.0;
   }

   public double distanceToHitbox(LivingEntity entity) {
      if (minecraftClient.player == null) {
         return 0.0;
      }
      Vec3 eyePos = minecraftClient.player.getEyePosition();
      AABB bounds = entity.getBoundingBox().inflate((double)entity.getPickRadius());
      double x = Mth.clamp(eyePos.x, bounds.minX, bounds.maxX);
      double y = Mth.clamp(eyePos.y, bounds.minY, bounds.maxY);
      double z = Mth.clamp(eyePos.z, bounds.minZ, bounds.maxZ);
      return eyePos.distanceTo(new Vec3(x, y, z));
   }

   private static float cameraDistanceToBounds(Entity entity) {
      if (RotationUtils.client.player == null) {
         return 0.0F;
      }
      Vec3 cameraPos = RotationUtils.client.player.getEyePosition(1.0F);
      AABB bounds = entity.getBoundingBox();
      double x = clampToBounds(cameraPos.x, bounds.minX, bounds.maxX);
      double y = clampToBounds(cameraPos.y, bounds.minY, bounds.maxY);
      double z = clampToBounds(cameraPos.z, bounds.minZ, bounds.maxZ);
      double deltaX = Math.abs(x - cameraPos.x);
      double deltaY = Math.abs(y - cameraPos.y);
      double deltaZ = Math.abs(z - cameraPos.z);
      return (float)Math.sqrt(Math.pow(deltaX, 2.0) + Math.pow(deltaY, 2.0) + Math.pow(deltaZ, 2.0));
   }

   private static double clampToBounds(double value, double minimum, double maximum) {
      return value > maximum ? maximum : value < minimum ? minimum : value;
   }
}
