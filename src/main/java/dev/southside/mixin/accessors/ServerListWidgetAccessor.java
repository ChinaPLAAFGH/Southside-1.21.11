package dev.southside.mixin.accessors;

import java.util.concurrent.ThreadPoolExecutor;
import net.minecraft.client.gui.screens.multiplayer.ServerSelectionList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ServerSelectionList.class)
public interface ServerListWidgetAccessor {
    @Accessor("THREAD_POOL")
    static ThreadPoolExecutor pinger() { throw new AssertionError(); }
}
