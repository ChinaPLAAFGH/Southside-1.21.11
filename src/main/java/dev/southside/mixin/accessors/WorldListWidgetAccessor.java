package dev.southside.mixin.accessors;

import java.util.List;
import net.minecraft.client.gui.screens.worldselection.WorldSelectionList;
import net.minecraft.world.level.storage.LevelSummary;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(WorldSelectionList.class)
public interface WorldListWidgetAccessor {
    @Invoker("pollLevelsIgnoreErrors") List<LevelSummary> loadedWorlds();
    @Accessor("currentlyDisplayedLevels") List<LevelSummary> visibleWorlds();
    @Invoker("handleNewLevels") void showWorlds(List<LevelSummary> worlds);
}
