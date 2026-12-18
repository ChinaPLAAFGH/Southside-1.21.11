package dev.southside.module.impl.render;

import cc.polyfrost.oneconfig.config.options.impl.Switch;
import dev.southside.event.Stage;
import dev.southside.event.events.AttackEntityEvent;
import dev.southside.event.events.PacketEvent;
import dev.southside.event.events.RemoveEntityEvent;
import dev.southside.event.events.SetWorldEvent;
import dev.southside.event.events.TickEvent;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.module.impl.misc.AntiBot;
import dev.southside.orbit.EventHandler;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

public class KillEffect extends Module {
   private static final long ATTACK_RECORD_LIFETIME_MS = 15_000L;
   private static final long LIGHTNING_COOLDOWN_MS = 5_000L;
   public final Switch all = new Switch("All", false);
   public final Switch mobs = new Switch("Mobs", false);
   private final ConcurrentMap<Integer, Long> attackedTimestamps = new ConcurrentHashMap<>();
   private final ConcurrentMap<Integer, Long> lightningTimestamps = new ConcurrentHashMap<>();

   public KillEffect() {
      super(Category.Render, "KillEffect", "Kill special effects");
   }

   @Override
   public void initPostRunnable() {
      super.initPostRunnable();
      addListener(all.getLabel(), this::updateSuffix);
      updateSuffix();
   }

   private void updateSuffix() {
      setSuffix(all.getValue() ? "All" : "Attacked");
   }

   @Override
   public void onDisable() {
      clearState();
   }

   @EventHandler
   public void onSetWorld(SetWorldEvent event) {
      clearState();
   }

   private void clearState() {
      attackedTimestamps.clear();
      lightningTimestamps.clear();
   }

   @EventHandler
   public void onTick(TickEvent event) {
      if (event.getState() == Stage.POST && mc.level != null && mc.player != null) {
         long now = System.currentTimeMillis();
         attackedTimestamps.entrySet().removeIf(entry -> now - entry.getValue() > ATTACK_RECORD_LIFETIME_MS);
         lightningTimestamps.entrySet().removeIf(entry -> now - entry.getValue() > LIGHTNING_COOLDOWN_MS);
      }
   }

   @EventHandler
   public void onAttackEntity(AttackEntityEvent event) {
      if (event.phase == Stage.POST && isValidTarget(event.entity)) {
         attackedTimestamps.put(event.entity.getId(), System.currentTimeMillis());
      }
   }

   @EventHandler
   public void onPacket(PacketEvent event) {
      if (mc.level != null && event.getPacket() instanceof ClientboundEntityEventPacket status && status.getEventId() == 3) {
         tryPlayKillEffect(status.getEntity(mc.level));
      }
   }

   @EventHandler
   public void onRemoveEntity(RemoveEntityEvent event) {
      tryPlayKillEffect(event.entity);
   }

   private boolean isValidTarget(Entity entity) {
      return mc.level != null && mc.player != null && entity instanceof LivingEntity && entity != mc.player
         && (mobs.getValue() || entity instanceof Player)
         && (!(entity instanceof Player) || !AntiBot.isBot(entity));
   }

   private void tryPlayKillEffect(Entity entity) {
      if (!isValidTarget(entity) || !all.getValue() && !attackedTimestamps.containsKey(entity.getId())) {
         return;
      }
      if (lightningTimestamps.putIfAbsent(entity.getId(), System.currentTimeMillis()) != null) {
         return;
      }
      ClientLevel world = mc.level;
      Vec3 position = entity.position();
      mc.execute(() -> {
         if (isEnabled() && mc.level == world) {
            LightningBolt lightning = new LightningBolt(EntityType.LIGHTNING_BOLT, world);
            lightning.snapTo(position.x, position.y, position.z);
            world.addEntity(lightning);
         }
      });
   }
}
