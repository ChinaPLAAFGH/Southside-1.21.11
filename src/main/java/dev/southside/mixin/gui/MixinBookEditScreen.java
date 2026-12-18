package dev.southside.mixin.gui;
import dev.southside.input.*;
import dev.southside.mixin.accessors.BookCursorPositionAccessor;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.screens.inventory.BookEditScreen;
import org.spongepowered.asm.mixin.*;
@Mixin(BookEditScreen.class)
public abstract class MixinBookEditScreen implements TextInputTarget {
    @Shadow private MultiLineEditBox page;
    @Override public void commitText(String text) {
        if (page != null && page.active) ((BookCursorPositionAccessor)page).southside$textField().insertText(text);
    }
}
