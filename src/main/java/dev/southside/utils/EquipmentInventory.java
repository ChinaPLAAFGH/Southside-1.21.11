package dev.southside.utils;

import java.util.AbstractList;
import java.util.List;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/** Live view in the original feet-to-head order, backed by 1.21.11 equipment slots. */
public final class EquipmentInventory {
    private EquipmentInventory() {}
    public static List<ItemStack> armor(Inventory inventory) {
        return new AbstractList<>() {
            @Override public int size() { return 4; }
            @Override public ItemStack get(int index) { java.util.Objects.checkIndex(index, 4); return inventory.getItem(36+index); }
            @Override public ItemStack set(int index, ItemStack stack) {
                ItemStack previous = get(index); inventory.setItem(36+index, stack); return previous;
            }
        };
    }
}
