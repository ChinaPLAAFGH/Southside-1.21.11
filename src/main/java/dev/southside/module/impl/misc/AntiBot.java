package dev.southside.module.impl.misc;

import dev.southside.Southside;
import dev.southside.orbit.EventHandler;
import dev.southside.event.events.SetWorldEvent;
import dev.southside.module.Category;
import dev.southside.module.Module;
import cc.polyfrost.oneconfig.config.options.impl.Switch;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public class AntiBot extends Module {
   public static final Switch checkShop = new Switch("Check Shop", true);
   public static final Switch checkInvisible = new Switch("Check Invisible", true);
   public static final Switch checkLatestBot = new Switch("Check LatestBot", true);
   private static final List<Player> acceptedPlayers = new ArrayList<>();

   @Override
   public void onDisable() {
      acceptedPlayers.clear();
   }

   public AntiBot() {
      super(Category.Misc, "AntiBot");
   }

   public static boolean isBot(Entity entity) {
      if (!Southside.INSTANCE.getModuleManager().getModuleByClass(AntiBot.class).isEnabled()) {
         return false;
      }
      if (!(entity instanceof Player player)) {
         return true;
      }
      if (player.getGameProfile().name().isEmpty() && checkShop.getValue()) {
         return true;
      }
      if (checkLatestBot.getValue()) {
         if (acceptedPlayers.contains(player)) {
            return false;
         }
         boolean armorEmpty = true;
         for (ItemStack armor : dev.southside.utils.EquipmentInventory.armor(player.getInventory())) {
            if (!armor.isEmpty()) {
               armorEmpty = false;
               break;
            }
         }
         boolean handsEmpty = player.getMainHandItem().isEmpty() && player.getOffhandItem().isEmpty();
         if (armorEmpty && handsEmpty) {
            float yaw = Math.abs(Mth.wrapDegrees(player.getYRot()));
            if (yaw <= 0.0F || Math.abs(yaw - 90.0F) <= 0.0F || Math.abs(yaw - 180.0F) <= 0.0F) {
               return true;
            }
            acceptedPlayers.add(player);
         }
      }
      return !player.isAlive() || player.isInvisible() || player.getHealth() == 0.0F;
   }

   @EventHandler
   public void onSetWorld(SetWorldEvent event) {
      acceptedPlayers.clear();
   }
}
