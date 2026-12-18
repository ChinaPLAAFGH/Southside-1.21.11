package dev.southside.mixin.misc;

import net.minecraft.client.server.IntegratedServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(IntegratedServer.class)
public abstract class MixinIntegratedServer implements dev.southside.mixininterfaces.IntegratedServerSkipSave {
    @Unique
    private boolean southside$skipSaveOnShutdown;

    @Inject(method = "saveEverything", at = @At("HEAD"), cancellable = true)
    private void skipSaveIfFlagged(boolean suppressLogs, boolean flush, boolean force, CallbackInfoReturnable<Boolean> cir) {
        if (southside$skipSaveOnShutdown) {
            cir.setReturnValue(true);
        }
    }

    @Override
    public void southside$setSkipSaveOnShutdown(boolean skip) {
        this.southside$skipSaveOnShutdown = skip;
    }
}
