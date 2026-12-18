package dev.southside.utils.combat;

import dev.southside.Southside;
import dev.southside.module.impl.client.Targets;
import dev.southside.module.impl.misc.AntiBot;
import dev.southside.module.impl.misc.Teams;
import dev.southside.player.FakePlayerEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;

public class TargetFilter {
   public static int compareByDistance(Entity first, Entity second) {
      return (int)(first.distanceTo(Minecraft.getInstance().player) - second.distanceTo(Minecraft.getInstance().player));
   }

   public static List<Entity> getTargetsWithinRange(float maxDistance) {
      return getTargetsInRange(Float.NEGATIVE_INFINITY, maxDistance);
   }

   public static List<Entity> getTargetsInRange(float minDistance, float maxDistance) {
      List<Entity> targets = new ArrayList<>();
      for (Entity entity : Minecraft.getInstance().level.entitiesForRendering()) {
         if (isValidTarget(entity)
            && entity.distanceTo(Minecraft.getInstance().player) >= minDistance
            && entity.distanceTo(Minecraft.getInstance().player) <= maxDistance) {
            targets.add(entity);
         }
      }

      targets.sort(TargetFilter::compareByDistance);
      return targets;
   }

   public static boolean isValidTarget(Entity entity) {
      if (!(entity instanceof LivingEntity)
         || entity == Minecraft.getInstance().player
         || entity instanceof FakePlayerEntity
         || !isTargetTypeEnabled(entity)) {
         return false;
      }
      if (!(entity instanceof Player player)) {
         return true;
      }
      if (Teams.isTeammate(player)) {
         return false;
      }
      if (Southside.INSTANCE.getFriendManager().friends.contains(player.getName().getString())) {
         return false;
      }
      return !AntiBot.isBot(player);
   }

   public static boolean isTargetTypeEnabled(Entity entity) {
      Targets targets = Targets.targets;
      if (entity instanceof Player) {
         return targets.players.getValue();
      }
      if (entity instanceof Mob && !(entity instanceof Villager) && !(entity instanceof Animal)) {
         return targets.mobs.getValue();
      }
      if (entity instanceof Villager) {
         return targets.villagers.getValue();
      }
      if (entity instanceof Animal) {
         return targets.animals.getValue();
      }
      return false;
   }

}
