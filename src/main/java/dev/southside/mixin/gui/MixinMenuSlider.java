package dev.southside.mixin.gui;

import dev.southside.gui.menu.MenuSliderAccess;
import net.minecraft.client.gui.components.AbstractSliderButton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(AbstractSliderButton.class)
public abstract class MixinMenuSlider implements MenuSliderAccess {
    @Shadow protected double value;
    @Override public double menuValue() { return value; }
}
