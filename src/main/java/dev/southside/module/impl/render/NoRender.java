package dev.southside.module.impl.render;

import dev.southside.orbit.EventHandler;
import dev.southside.event.events.MotionEvent;
import dev.southside.module.Category;
import dev.southside.module.Module;
import cc.polyfrost.oneconfig.config.options.impl.Switch;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Entity.RemovalReason;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.projectile.throwableitemprojectile.AbstractThrownPotion;

public class NoRender extends Module {
   public final Switch potions = new Switch("Potions", false);
   public final Switch explosions = new Switch("Explosions", false);
   public final Switch flowerRocket = new Switch("FlowerRocket", false);
   public final Switch hurtCam = new Switch("HurtCam", false);
   public final Switch armor = new Switch("Armor", false);
   public final Switch noArmorStands = new Switch("NoArmorStands", false);
   public final Switch breakParticles = new Switch("BreakParticles", false);
   public final Switch bossbar = new Switch("Bossbar", false);
   public final Switch nausea = new Switch("Nausea", false);
   public final Switch blindness = new Switch("Blindness", false);
   public final Switch vanillaEffects = new Switch("Vanilla Effects", false);
   public final Switch fishingHook = new Switch("Fishing Hook", true);

   @EventHandler
   public void onMotion(MotionEvent motionEvent) {
      boolean hidePotions = potions.getValue();
      boolean hideArmorStands = noArmorStands.getValue();
      if (mc.player == null || mc.level == null || !hidePotions && !hideArmorStands) {
         return;
      }
      List<Entity> hiddenEntities = new ArrayList<>();
      for (Entity entity : mc.level.entitiesForRendering()) {
         if (hidePotions && entity instanceof AbstractThrownPotion || hideArmorStands && entity instanceof ArmorStand) {
            hiddenEntities.add(entity);
         }
      }
      for (Entity entity : hiddenEntities) {
         mc.level.removeEntity(entity.getId(), RemovalReason.KILLED);
      }
   }

   public NoRender() {
      super(Category.Render, "NoRender", "remove rendering");
   }
}
