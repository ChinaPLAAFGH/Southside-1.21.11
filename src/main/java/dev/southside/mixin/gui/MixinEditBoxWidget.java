package dev.southside.mixin.gui;

import dev.southside.mixin.accessors.EditBoxLineAccessor;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractTextAreaWidget;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.components.MultilineTextField;
import net.minecraft.network.chat.Component;
import dev.southside.input.TextInputManager;
import dev.southside.input.TextInputTarget;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MultiLineEditBox.class)
public abstract class MixinEditBoxWidget extends AbstractTextAreaWidget implements TextInputTarget {
    @Shadow @Final private MultilineTextField textField;
    @Shadow @Final private Font font;

    protected MixinEditBoxWidget(int x, int y, int width, int height, Component message) {
        super(x, y, width, height, message);
    }

    @Override
    public void commitText(String text) {
        if (isFocused() && active && visible) textField.insertText(text);
    }

    @Inject(method = "setFocused", at = @At("TAIL"))
    private void changeInputFocus(boolean focused, CallbackInfo callback) {
        if (focused) TextInputManager.INSTANCE.focus(this);
        else TextInputManager.INSTANCE.stopTextInput(this);
    }

    @Inject(method = "renderContents", at = @At("TAIL"))
    private void updateInputArea(GuiGraphics context, int mouseX, int mouseY, float delta, CallbackInfo callback) {
        if (!isFocused() || !active || !visible) {
            TextInputManager.INSTANCE.stopTextInput(this);
            return;
        }
        int lineIndex = textField.getLineAtCursor();
        EditBoxLineAccessor line = (EditBoxLineAccessor) (Object) textField.getLineView(lineIndex);
        int x = getInnerLeft() + font.width(textField.value().substring(line.getBeginIndex(), textField.cursor()));
        int y = getInnerTop() + lineIndex * font.lineHeight;
        TextInputManager.INSTANCE.setGuiArea(this, context, x, y, x + 1, y + font.lineHeight + 1);
    }
}
