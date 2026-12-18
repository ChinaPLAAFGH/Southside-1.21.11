package dev.southside.module.impl.movement;

import dev.southside.Southside;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.utils.EnchantmentUtil;
import net.minecraft.world.item.enchantment.Enchantments;

public class KeepSprint extends Module {
   public KeepSprint() {
      super(Category.Movement, "KeepSprint");
   }

   public static boolean shouldKeepSprint() {
      return mc.player != null
         && Southside.INSTANCE.getModuleManager().getModuleByClass(KeepSprint.class).isEnabled()
         && EnchantmentUtil.getLevel(Enchantments.KNOCKBACK, mc.player.getMainHandItem()) <= 0
         && EnchantmentUtil.getLevel(Enchantments.KNOCKBACK, mc.player.getOffhandItem()) <= 0;
   }
}
