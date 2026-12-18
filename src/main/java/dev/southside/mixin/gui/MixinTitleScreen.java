package dev.southside.mixin.gui;

import dev.southside.netease.NelScreen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin(TitleScreen.class)
public abstract class MixinTitleScreen extends Screen {
    protected MixinTitleScreen(Component title) { super(title); }

    @ModifyArgs(method = "createNormalMenuOptions", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/components/Button;builder(Lnet/minecraft/network/chat/Component;Lnet/minecraft/client/gui/components/Button$OnPress;)Lnet/minecraft/client/gui/components/Button$Builder;"))
    private void replaceRealmsWithNel(Args args) {
        Component label = args.get(0);
        if (label.getContents() instanceof TranslatableContents content && "menu.online".equals(content.getKey())) {
            args.set(0, Component.literal("NEL 内置进服"));
            args.set(1, (Button.OnPress) button -> minecraft.setScreen(new NelScreen(this)));
        }
    }
}
