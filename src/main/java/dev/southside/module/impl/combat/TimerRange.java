package dev.southside.module.impl.combat;

import cc.polyfrost.oneconfig.config.options.impl.Slider;
import cc.polyfrost.oneconfig.config.options.impl.Switch;
import dev.southside.Southside;
import dev.southside.orbit.EventHandler;
import dev.southside.event.Stage;
import dev.southside.event.events.TickEvent;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.utils.MinecraftTickTimerUtils;
import dev.southside.utils.combat.TargetFilter;
import net.minecraft.world.entity.player.Player;

public class TimerRange extends Module {
   public final Slider range = new Slider("Range", 3.0, 3.0, 6.0, 0.02);
   public final Slider boost = new Slider("Boost", 4.0, 1.0, 9.0, 0.1);
   public final Slider slowSpeed = new Slider("SlowSpeed", 0.2, 0.1, 0.9, 0.02);
   public final Switch onlyGround = new Switch("OnlyGround", true);
   public final Switch notOnEat = new Switch("NotOnEat", true);
   public final Switch onlyKillAura = new Switch("OnlyKillaura", true);
   private Phase phase = Phase.OUTSIDE_RANGE;
   private Player target;

   public TimerRange() {
      super(Category.Combat, "TimerRange", "Boost timer when enemies enter range");
   }

   public Player findTarget() {
      if (KillAura.target != null
         && Module.minecraftClient.player.distanceTo(KillAura.target) < this.range.getValue().floatValue()
         && KillAura.target instanceof Player) {
         return (Player)KillAura.target;
      }

      double nearestDistance = Double.MAX_VALUE;
      Player nearestPlayer = null;
      for (Player player : Module.minecraftClient.level.players()) {
         if (player != Module.minecraftClient.player && TargetFilter.isValidTarget(player)) {
            double distance = Module.minecraftClient.player.distanceTo(player);
            if (distance <= this.range.getValue().floatValue() && distance < nearestDistance) {
               nearestDistance = distance;
               nearestPlayer = player;
            }
         }
      }
      return nearestPlayer;
   }

   @Override
   public void onDisable() {
      if (Module.minecraftClient.player != null) {
         MinecraftTickTimerUtils.setMultiplier(1.0F);
      }
   }

   @EventHandler
   public void onTick(TickEvent event) {
      if (event.getState() == Stage.POST || Module.minecraftClient.level == null || Module.minecraftClient.player == null) {
         return;
      }
      if (this.onlyGround.getValue() && !Module.minecraftClient.player.onGround()) {
         MinecraftTickTimerUtils.setMultiplier(1.0F);
         return;
      }
      if (this.notOnEat.getValue() && Module.minecraftClient.player.isUsingItem()) {
         MinecraftTickTimerUtils.setMultiplier(1.0F);
         return;
      }
      if (this.onlyKillAura.getValue() && !Southside.INSTANCE.getModuleManager().getModuleByClass(KillAura.class).isEnabled()) {
         MinecraftTickTimerUtils.setMultiplier(1.0F);
         return;
      }

      this.target = this.findTarget();
      if (this.target == null) {
         this.phase = this.phase == Phase.IN_RANGE ? Phase.LEAVING_RANGE : Phase.OUTSIDE_RANGE;
      } else {
         this.phase = this.phase == Phase.OUTSIDE_RANGE ? Phase.ENTERING_RANGE : Phase.IN_RANGE;
      }
      float multiplier = switch (this.phase) {
         case ENTERING_RANGE -> this.boost.getValue().floatValue();
         case LEAVING_RANGE -> this.slowSpeed.getValue().floatValue();
         default -> 1.0F;
      };
      MinecraftTickTimerUtils.setMultiplier(multiplier);
   }

   private enum Phase {
      OUTSIDE_RANGE,
      ENTERING_RANGE,
      IN_RANGE,
      LEAVING_RANGE
   }
}
