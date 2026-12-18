package dev.southside.mixin.gui;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.southside.gui.menu.MenuPage;
import dev.southside.gui.menu.MenuPageHost;
import dev.southside.gui.menu.MenuScreens;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Screen.class)
public abstract class MixinMenuScreen implements MenuPageHost {
    @Unique private MenuPage southsideMenuPage;

    @Override public MenuPage menuPage() {
        if (southsideMenuPage == null) southsideMenuPage = new MenuPage((Screen) (Object) this);
        return southsideMenuPage;
    }

    @ModifyVariable(method = {"init(II)V", "resize"},
            at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private int menuPageWidth(int width) {
        return MenuScreens.pageWidth((Screen) (Object) this, width);
    }

    @ModifyVariable(method = {"init(II)V", "resize"},
            at = @At("HEAD"), argsOnly = true, ordinal = 1)
    private int menuPageHeight(int height) {
        return MenuScreens.pageHeight((Screen) (Object) this, height);
    }

    @WrapMethod(method = "renderWithTooltipAndSubtitles")
    private void renderMenuScene(GuiGraphics context, int mouseX, int mouseY, float delta, Operation<Void> original) {
        Screen screen = (Screen) (Object) this;
        if (MenuScreens.applies(screen)) MenuScreens.render(screen, context, mouseX, mouseY, delta);
        else original.call(context, mouseX, mouseY, delta);
    }
}
