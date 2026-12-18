package dev.southside.utils;

import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;

/** Item roles follow 1.21.11 tags and components rather than removed item subclasses. */
public final class ItemKinds {
    private ItemKinds() {}
    public static boolean isSword(Item item) { return item.builtInRegistryHolder().is(ItemTags.SWORDS); }
    public static boolean isPickaxe(Item item) { return item.builtInRegistryHolder().is(ItemTags.PICKAXES); }
    public static boolean isArmor(Item item) {
        var equippable = item.components().get(DataComponents.EQUIPPABLE);
        return equippable != null && equippable.slot().isArmor();
    }
}
