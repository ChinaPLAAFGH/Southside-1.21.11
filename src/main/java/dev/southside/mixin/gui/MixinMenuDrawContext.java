package dev.southside.mixin.gui;

import dev.southside.gui.menu.MenuScreens;
import dev.southside.gui.menu.MenuTheme;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiGraphics.class)
public abstract class MixinMenuDrawContext {
    @Inject(method = {"enableScissor", "disableScissor"}, at = @At("RETURN"))
    private void menuClip(CallbackInfo callback) {
        if (MenuScreens.renderingPage()) MenuTheme.setClip(((GuiGraphics)(Object)this).peekScissorStack());
    }
}
