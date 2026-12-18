package dev.southside.mixininterfaces;

import java.util.function.Supplier;
import net.minecraft.world.entity.player.PlayerSkin;

/** Refresh an existing player-list entry without losing its game/chat/TAB state. */
public interface PlayerSkinAccess {
    void southside$setSkinTextures(Supplier<PlayerSkin> textures);
}
