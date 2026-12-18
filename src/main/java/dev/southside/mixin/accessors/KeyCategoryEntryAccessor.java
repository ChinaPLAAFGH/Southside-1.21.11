package dev.southside.mixin.accessors;

import net.minecraft.client.gui.screens.options.controls.KeyBindsList;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(KeyBindsList.CategoryEntry.class)
public interface KeyCategoryEntryAccessor {
    @Accessor("categoryName") net.minecraft.client.gui.components.FocusableTextWidget categoryWidget();
}
