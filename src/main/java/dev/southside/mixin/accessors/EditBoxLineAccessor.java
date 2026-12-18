package dev.southside.mixin.accessors;

import net.minecraft.client.gui.components.MultilineTextField;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(MultilineTextField.StringView.class)
public interface EditBoxLineAccessor {
    @Accessor("beginIndex") int getBeginIndex();
}
