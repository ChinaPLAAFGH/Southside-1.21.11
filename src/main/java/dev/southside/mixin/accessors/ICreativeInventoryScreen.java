package dev.southside.mixin.accessors;

import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.item.CreativeModeTab;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin({CreativeModeInventoryScreen.class})
public interface ICreativeInventoryScreen {
   @Accessor("selectedTab")
   static CreativeModeTab getSelectedTab() {
      return null;
   }
}
