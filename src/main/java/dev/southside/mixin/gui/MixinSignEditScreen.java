package dev.southside.mixin.gui;

import dev.southside.input.TextInputManager;
import dev.southside.input.TextInputTarget;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.font.TextFieldHelper;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractSignEditScreen.class)
public abstract class MixinSignEditScreen extends Screen implements TextInputTarget {
    @Shadow @Final protected SignBlockEntity sign;
    @Shadow @Final private String[] messages;
    @Shadow private int line;
    @Shadow private TextFieldHelper signField;

    protected MixinSignEditScreen(Component title) {
        super(title);
    }

    @Override
    public void commitText(String text) {
        if (signField != null) signField.insertText(text);
    }

    @Inject(method = "renderSignText", at = @At("TAIL"))
    private void updateInputArea(GuiGraphics context, CallbackInfo callback) {
        if (signField == null) return;
        String text = messages[line];
        int cursor = Math.max(0, Math.min(text.length(), signField.getCursorPos()));
        int x = font.width(text.substring(0, cursor)) - font.width(text) / 2;
        int y = (line - 2) * sign.getTextLineHeight();
        TextInputManager.INSTANCE.setGuiArea(this, context, x, y, x + 1, y + sign.getTextLineHeight());
    }
}
