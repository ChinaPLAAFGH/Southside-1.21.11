package dev.southside.mixin.accessors;

import net.minecraft.client.OptionInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(OptionInstance.OptionInstanceSliderButton.class)
public interface OptionSliderWidgetAccessor {
    // 不能和原方法同名：applyPendingValue 本身是 public，同名的 invoker 会被合并成同一个方法，调用自己导致无限递归（StackOverflowError）
    @Invoker("applyUnsavedValue") void southside$applyPendingValue();
}
