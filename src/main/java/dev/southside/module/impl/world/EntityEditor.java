package dev.southside.module.impl.world;

import cc.polyfrost.oneconfig.config.options.impl.Dropdown;
import cc.polyfrost.oneconfig.config.options.impl.Switch;
import dev.southside.Southside;
import dev.southside.module.Category;
import dev.southside.module.Module;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;

public class EntityEditor extends Module {
   public final Dropdown model = new Dropdown(
      "Model", "Pig", "Pig", "Sheep", "Wolf", "Camel", "Donkey", "Creeper", "Skeleton", "Zombie", "Blaze", "Iron Golem"
   );
   public final Switch allEntities = new Switch("All Entities", false);
   public final Switch players = new Switch("Players", true);
   public final Switch mobs = new Switch("Mobs", false);

   public EntityEditor() {
      super(Category.World, "EntityEditor", "Replace entity models");
   }

   @Override
   public void initPostRunnable() {
      super.initPostRunnable();
      this.addListener(this.model.getLabel(), this::updateInfoText);
      this.hideIf(this.players.getLabel(), this.allEntities::getValue);
      this.hideIf(this.mobs.getLabel(), this.allEntities::getValue);
      this.updateInfoText();
   }

   private void updateInfoText() {
      this.setSuffix(this.model.getCurrentValue());
   }

   public static EntityEditor getInstance() {
      try {
         return Southside.INSTANCE.getModuleManager().getModuleByClass(EntityEditor.class);
      } catch (Exception ignored) {
         return null;
      }
   }

   public static EntityType<? extends Mob> getModelEntityType() {
      EntityEditor editor = getInstance();
      if (editor == null) {
         return EntityType.PIG;
      }
      return switch (editor.model.getValue()) {
         case 1 -> EntityType.SHEEP;
         case 2 -> EntityType.WOLF;
         case 3 -> EntityType.CAMEL;
         case 4 -> EntityType.DONKEY;
         case 5 -> EntityType.CREEPER;
         case 6 -> EntityType.SKELETON;
         case 7 -> EntityType.ZOMBIE;
         case 8 -> EntityType.BLAZE;
         case 9 -> EntityType.IRON_GOLEM;
         default -> EntityType.PIG;
      };
   }

   public static int getModelModeIndex() {
      EntityEditor editor = getInstance();
      return editor == null ? 0 : editor.model.getValue();
   }

   public static boolean shouldReplaceEntity(Entity entity) {
      if (minecraftClient.player == null || entity == minecraftClient.player) {
         return false;
      }
      EntityEditor editor = getInstance();
      if (editor == null || !editor.isEnabled()) {
         return false;
      }
      if (editor.allEntities.getValue()) {
         return entity instanceof LivingEntity;
      }
      return editor.players.getValue() && entity instanceof Player
         || editor.mobs.getValue() && entity instanceof Mob;
   }
}
