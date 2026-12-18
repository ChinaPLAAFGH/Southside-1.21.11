package dev.southside.mixin.hud;

import dev.southside.netease.NelScreen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(JoinMultiplayerScreen.class)
public abstract class MixinMultiplayerScreen extends Screen {
    protected MixinMultiplayerScreen(Component title) { super(title); }

    @Inject(method = "init", at = @At("TAIL"))
    private void addNelEntry(CallbackInfo callback) {
        addRenderableWidget(Button.builder(Component.literal("NEL 内置进服"),
                button -> minecraft.setScreen(new NelScreen(this)))
                .bounds(8, 5, 106, 20).build());
    }
}
