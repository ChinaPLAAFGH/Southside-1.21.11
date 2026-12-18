package dev.southside.module.impl.render;

import cc.polyfrost.oneconfig.config.core.OneColor;
import cc.polyfrost.oneconfig.config.options.impl.Dropdown;
import cc.polyfrost.oneconfig.config.options.impl.Switch;
import dev.southside.module.Category;
import dev.southside.module.Module;
import java.awt.Color;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.scores.PlayerTeam;

public class Glow extends Module {
   private static final Color CRYSTAL_COLOR = new Color(170, 60, 255);
   private static final Color GOD_AXE_COLOR = new Color(255, 215, 0);
   private static final Color TOTEM_COLOR = new Color(255, 150, 60);
   private static final Color SLIME_COLOR = new Color(90, 255, 120);
   private static final Color DIAMOND_COLOR = new Color(120, 220, 255);
   private static final Color EMERALD_COLOR = new Color(0, 210, 80);
   public final Dropdown mode = new Dropdown("Mode", "Teams", "Teams", "Bedwars", "Custom");
   public final cc.polyfrost.oneconfig.config.options.impl.Color teammateColor =
      new cc.polyfrost.oneconfig.config.options.impl.Color("Teammate Color", new OneColor(0, 255, 140));
   public final cc.polyfrost.oneconfig.config.options.impl.Color enemyColor =
      new cc.polyfrost.oneconfig.config.options.impl.Color("Enemy Color", new OneColor(255, 70, 70));
   public final Switch useArmorColor = new Switch("Use Armor Color", true);
   public final cc.polyfrost.oneconfig.config.options.impl.Color fallbackColor =
      new cc.polyfrost.oneconfig.config.options.impl.Color("Fallback Color", new OneColor(255, 255, 255));
   public final cc.polyfrost.oneconfig.config.options.impl.Color playerColor =
      new cc.polyfrost.oneconfig.config.options.impl.Color("Player Color", new OneColor(255, 255, 255));
   public final cc.polyfrost.oneconfig.config.options.impl.Color animalColor =
      new cc.polyfrost.oneconfig.config.options.impl.Color("Animal Color", new OneColor(0, 255, 0));
   public final cc.polyfrost.oneconfig.config.options.impl.Color monsterColor =
      new cc.polyfrost.oneconfig.config.options.impl.Color("Monster Color", new OneColor(255, 0, 0));
   public final cc.polyfrost.oneconfig.config.options.impl.Color itemColor =
      new cc.polyfrost.oneconfig.config.options.impl.Color("Item Color", new OneColor(255, 215, 0));
   public final Switch itemsGlow = new Switch("Items Glow", false);
   public final Switch godItems = new Switch("God Items", true);
   public final Switch bedwarsItems = new Switch("Bedwars Items", false);

   public Glow() {
      super(Category.Render, "Glow", "实体描边发光");
   }

   @Override
   public void initPostRunnable() {
      super.initPostRunnable();
      addListener(mode.getLabel(), () -> setSuffix(mode.getCurrentValue()));
      hideIf(teammateColor.getLabel(), () -> !isColorMode("Teams"));
      hideIf(enemyColor.getLabel(), () -> !isColorMode("Teams"));
      hideIf(useArmorColor.getLabel(), () -> !isColorMode("Bedwars"));
      hideIf(fallbackColor.getLabel(), () -> !isColorMode("Bedwars"));
      hideIf(playerColor.getLabel(), () -> !isColorMode("Custom"));
      hideIf(animalColor.getLabel(), () -> !isColorMode("Custom"));
      hideIf(monsterColor.getLabel(), () -> !isColorMode("Custom"));
      hideIf(itemColor.getLabel(), () -> !isColorMode("Custom"));
      hideIf(godItems.getLabel(), () -> !itemsGlow.getValue());
      hideIf(bedwarsItems.getLabel(), () -> !itemsGlow.getValue());
      setSuffix(mode.getCurrentValue());
   }

   private boolean isColorMode(String name) {
      return isEnabled() && mode.isMode(name);
   }

   public boolean shouldGlow(Entity entity) {
      if (!isEnabled() || entity == null || mc.player == null || entity == mc.player) {
         return false;
      }
      if (entity instanceof Player player) {
         return player.isAlive();
      }
      if (itemsGlow.getValue() && entity instanceof ItemEntity item) {
         return getItemColor(item.getItem()) != null;
      }
      return isColorMode("Custom") && entity instanceof LivingEntity living && living.isAlive()
         && (entity instanceof Animal || entity instanceof Enemy);
   }

   public int getEntityGlowColor(Entity entity) {
      if (entity == null) {
         return -1;
      }
      if (entity instanceof Player player && player.isAlive()) {
         Color special = getHeldSpecialItemColor(player);
         if (special != null) {
            return special.getRGB();
         }
         if (mode.isMode("Bedwars")) {
            return (useArmorColor.getValue() ? getArmorColor(player) : fallbackColor.getValue().toJavaColor()).getRGB();
         }
         if (mode.isMode("Custom")) {
            return playerColor.getValue().toJavaColor().getRGB();
         }
         return (areTeammates(player) ? teammateColor : enemyColor).getValue().toJavaColor().getRGB();
      }
      if (itemsGlow.getValue() && entity instanceof ItemEntity item) {
         Color color = getItemColor(item.getItem());
         if (color != null) {
            return color.getRGB();
         }
      }
      if (isColorMode("Custom")) {
         if (entity instanceof Animal) {
            return animalColor.getValue().toJavaColor().getRGB();
         }
         if (entity instanceof Enemy) {
            return monsterColor.getValue().toJavaColor().getRGB();
         }
      }
      PlayerTeam team = entity.getTeam();
      Integer color = team == null ? null : team.getColor().getColor();
      return color == null ? -1 : 0xFF000000 | color;
   }

   private Color getArmorColor(Player player) {
      for (int slot = 3; slot >= 2; slot--) {
         ItemStack armor = player.getInventory().getItem(36 + slot);
         if (!armor.isEmpty() && dev.southside.utils.ItemKinds.isArmor(armor.getItem()) && armor.is(ItemTags.DYEABLE)) {
            int color = DyedItemColor.getOrDefault(armor, 0);
            if (color != 0) {
               return new Color(color | 0xFF000000, true);
            }
         }
      }
      return fallbackColor.getValue().toJavaColor();
   }

   private boolean areTeammates(Player player) {
      if (mc.player == null) {
         return false;
      }
      PlayerTeam localTeam = getScoreboardTeam(mc.player);
      PlayerTeam otherTeam = getScoreboardTeam(player);
      if (localTeam == null || otherTeam == null) {
         return false;
      }
      if (localTeam.getName().equals(otherTeam.getName())) {
         return true;
      }
      Integer color = localTeam.getColor() == null ? null : localTeam.getColor().getColor();
      Integer otherColor = otherTeam.getColor() == null ? null : otherTeam.getColor().getColor();
      return color != null && color.equals(otherColor);
   }

   private PlayerTeam getScoreboardTeam(Player player) {
      if (mc.getConnection() == null) {
         return null;
      }
      PlayerInfo entry = mc.getConnection().getPlayerInfo(player.getUUID());
      return entry == null ? null : entry.getTeam();
   }

   private Color getItemColor(ItemStack stack) {
      if (stack.isEmpty()) {
         return null;
      }
      if (godItems.getValue()) {
         Color special = getSpecialItemColor(stack);
         if (special != null) {
            return special;
         }
      }
      if (bedwarsItems.getValue()) {
         if (stack.is(Items.DIAMOND)) {
            return DIAMOND_COLOR;
         }
         if (stack.is(Items.EMERALD)) {
            return EMERALD_COLOR;
         }
      }
      return isColorMode("Custom") ? itemColor.getValue().toJavaColor() : null;
   }

   private Color getHeldSpecialItemColor(LivingEntity entity) {
      if (!itemsGlow.getValue() || !godItems.getValue()) {
         return null;
      }
      Color mainHand = getSpecialItemColor(entity.getMainHandItem());
      return mainHand != null ? mainHand : getSpecialItemColor(entity.getOffhandItem());
   }

   private Color getSpecialItemColor(ItemStack stack) {
      if (stack.isEmpty()) {
         return null;
      }
      if (stack.is(Items.END_CRYSTAL)) {
         return CRYSTAL_COLOR;
      }
      if (stack.is(Items.GOLDEN_AXE) && stack.getComponents().toString().contains("一刀999!")) {
         return GOD_AXE_COLOR;
      }
      if (stack.is(Items.TOTEM_OF_UNDYING)) {
         return TOTEM_COLOR;
      }
      return stack.is(Items.SLIME_BALL) ? SLIME_COLOR : null;
   }
}
