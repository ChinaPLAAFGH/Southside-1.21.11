package dev.southside.mixin.gui;

import dev.southside.input.TextInputManager;
import dev.southside.input.TextInputTarget;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EditBox.class)
public abstract class MixinTextFieldWidget implements TextInputTarget {
    @Shadow @Final private Font font;
    @Shadow private boolean isEditable;
    @Shadow private int displayPos;

    @Override
    public void commitText(String text) {
        EditBox field = (EditBox) (Object) this;
        if (field.isFocused() && field.active && field.isVisible() && isEditable) field.insertText(text);
    }

    @Inject(method = "setFocused", at = @At("TAIL"))
    private void changeInputFocus(boolean focused, CallbackInfo callback) {
        if (focused && isEditable) TextInputManager.INSTANCE.focus(this);
        else TextInputManager.INSTANCE.stopTextInput(this);
    }

    @Inject(method = "setEditable", at = @At("TAIL"))
    private void changeEditable(boolean isEditable, CallbackInfo callback) {
        if (!isEditable) TextInputManager.INSTANCE.stopTextInput(this);
    }

    @Inject(method = "renderWidget", at = @At("TAIL"))
    private void updateInputArea(GuiGraphics context, int mouseX, int mouseY, float delta, CallbackInfo callback) {
        EditBox field = (EditBox) (Object) this;
        if (!field.isFocused() || !field.active || !field.isVisible() || !isEditable) {
            TextInputManager.INSTANCE.stopTextInput(this);
            return;
        }
        int cursor = Math.max(displayPos, Math.min(field.getValue().length(), field.getCursorPosition()));
        int x = field.getX() + (field.isBordered() ? 4 : 0)
                + Math.min(field.getInnerWidth(), font.width(field.getValue().substring(displayPos, cursor)));
        int y = field.isBordered() ? field.getY() + (field.getHeight() - 8) / 2 : field.getY();
        TextInputManager.INSTANCE.setGuiArea(this, context, x, y, x + 1, y + font.lineHeight + 1);
    }
}
