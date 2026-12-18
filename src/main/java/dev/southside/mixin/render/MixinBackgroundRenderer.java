package dev.southside.mixin.render;
import dev.southside.Southside;
import dev.southside.module.impl.render.NoRender;
import net.minecraft.client.renderer.fog.environment.MobEffectFogEnvironment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(MobEffectFogEnvironment.class)
public abstract class MixinBackgroundRenderer {
    @Inject(method = "isApplicable", at = @At("HEAD"), cancellable = true)
    private void southside$hideEffectFog(CallbackInfoReturnable<Boolean> ci) {
        NoRender module = Southside.INSTANCE.getModuleManager().getModuleByClass(NoRender.class);
        if (module.isEnabled() && module.blindness.getValue()) ci.setReturnValue(false);
    }
}
