package dev.southside.mixin.accessors;

import net.minecraft.client.gui.screens.packs.TransferableSelectionList;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(TransferableSelectionList.class)
public interface PackListWidgetAccessor {
    @Accessor("title") Component title();
}
