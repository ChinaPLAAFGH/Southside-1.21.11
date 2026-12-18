package dev.southside.gui.menu;

import com.mojang.authlib.GameProfile;
import dev.southside.Southside;
import dev.southside.module.impl.render.PlayerAppearance;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.world.entity.player.PlayerSkin;

public final class MenuSkin {
    private GameProfile profile;
    private User session;
    private Supplier<PlayerSkin> accountSkin;

    private static boolean isOffline(User user) {
        String token = user.getAccessToken();
        return token == null || token.isBlank() || token.equals("0") || token.equals("-1");
    }

    public PlayerSkin get() {
        Minecraft client = Minecraft.getInstance();
        User currentSession = client.getUser();
        GameProfile currentProfile = client.getGameProfile();
        if (session != currentSession || !currentProfile.equals(profile)) {
            session = currentSession;
            profile = currentProfile;
            accountSkin = isOffline(currentSession)
                    ? () -> DefaultPlayerSkin.get(currentProfile)
                    : client.getSkinManager().createLookup(currentProfile, false);
        }
        PlayerSkin skin = accountSkin.get();
        if (!isOffline(currentSession)) return skin;
        PlayerAppearance appearance = Southside.INSTANCE.getModuleManager().getModuleByClass(PlayerAppearance.class);
        if (appearance == null) return skin;
        return new PlayerSkin(new net.minecraft.core.ClientAsset.ResourceTexture(appearance.getMenuSkinTexture(), appearance.getMenuSkinTexture()), null, null, skin.model(), false);
    }
}
