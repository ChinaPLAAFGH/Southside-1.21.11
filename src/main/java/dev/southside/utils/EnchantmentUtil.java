package dev.southside.utils;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

public class EnchantmentUtil {
    public static int getLevel(ResourceKey<Enchantment> enchantment, ItemStack stack) {
        if (stack == null) {
            return 0;
        }
        return stack.getEnchantments().keySet().stream()
                .filter(entry -> entry.is(enchantment))
                .mapToInt(entry -> EnchantmentHelper.getItemEnchantmentLevel(entry, stack))
                .findFirst()
                .orElse(0);
    }
}
