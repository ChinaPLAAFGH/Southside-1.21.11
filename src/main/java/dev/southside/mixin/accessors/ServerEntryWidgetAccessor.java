package dev.southside.mixin.accessors;

import net.minecraft.client.gui.screens.multiplayer.ServerSelectionList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(ServerSelectionList.OnlineServerEntry.class)
public interface ServerEntryWidgetAccessor {
    @Invoker("refreshStatus") void updateStatus();
    @Invoker("lambda$renderContent$2") void ping();
}
