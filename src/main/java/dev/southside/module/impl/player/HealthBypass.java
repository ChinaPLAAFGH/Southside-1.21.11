package dev.southside.module.impl.player;

import cc.polyfrost.oneconfig.config.options.impl.Switch;
import dev.southside.event.events.PacketEvent;
import dev.southside.event.events.PlayerTickEvent;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.orbit.EventHandler;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.network.protocol.game.ClientboundSetScorePacket;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;

public class HealthBypass extends Module {
   public final Switch smooth = new Switch("Smooth", false);

   private static final Map<String, Integer> healthScores = new HashMap<>();
   private static final Map<String, Float> smoothedHealth = new HashMap<>();

   public HealthBypass() {
      super(Category.Player, "HealthBypass", "视奸正确的血量");
   }

   @Override
   public void onDisable() {
      smoothedHealth.clear();
      super.onDisable();
   }

   @EventHandler
   public void onPacket(PacketEvent event) {
      if (!(event.getPacket() instanceof ClientboundSetScorePacket packet)
         || mc.level == null || packet.objectiveName() == null) {
         return;
      }
      Objective objective = mc.level.getScoreboard().getObjective(packet.objectiveName());
      if (mc.level.getScoreboard().getDisplayObjective(DisplaySlot.BELOW_NAME) == objective) {
         mc.execute(() -> {
            if (mc.player != null && !packet.owner().equals(mc.player.getGameProfile().name())) {
               healthScores.put(packet.owner(), packet.score());
            }
         });
      }
   }

   @EventHandler
   public void onPlayerTick(PlayerTickEvent event) {
      if (mc.level == null) {
         return;
      }
      for (Player player : mc.level.players()) {
         if (player == mc.player) {
            continue;
         }
         String name = player.getName().getString();
         Integer score = healthScores.get(name);
         if (score == null) {
            continue;
         }
         float health = Math.max(1, score);
         if (smooth.getValue()) {
            float previousHealth = smoothedHealth.getOrDefault(name, health);
            float nextHealth = previousHealth + (health - previousHealth) * 0.3F;
            if (Math.abs(health - nextHealth) < 0.1F) {
               nextHealth = health;
            }
            smoothedHealth.put(name, nextHealth);
            health = nextHealth;
         }
         player.setHealth(health);
      }
   }
}
