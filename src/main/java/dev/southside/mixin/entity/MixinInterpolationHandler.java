package dev.southside.mixin.entity;

import dev.southside.manager.ServerPacketManager;
import dev.southside.mixininterfaces.PositionAccess;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Maintains the delayed server-position history at the new interpolation boundary. */
@Mixin(InterpolationHandler.class)
public abstract class MixinInterpolationHandler {
    @Shadow @Final private Entity entity;
    @Shadow private int interpolationSteps;
    @Inject(method = "interpolateTo", at = @At("TAIL"))
    private void southside$target(Vec3 target, float yaw, float pitch, CallbackInfo ci) {
        if (entity instanceof RemotePlayer player) {
            var position = (PositionAccess)player;
            int ticks = interpolationSteps;
            southside$queue(() -> { position.setTargetPosition(target); position.setInterpolationTicks(ticks); });
        }
    }
    @Inject(method = "cancel", at = @At("HEAD"))
    private void southside$cancel(CallbackInfo ci) {
        if (entity instanceof RemotePlayer player) southside$queue(() -> ((PositionAccess)player).setInterpolationTicks(0));
    }
    @Unique private static void southside$queue(Runnable update) {
        if (ServerPacketManager.deSyncing) {
            synchronized (ServerPacketManager.packetQueue) { ServerPacketManager.packetQueue.add(update); }
        } else update.run();
    }
    @Redirect(method = "interpolate", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/Entity;setPos(Lnet/minecraft/world/phys/Vec3;)V"))
    private void southside$separateRemoteBounds(Entity entity, Vec3 position) {
        if (entity instanceof RemotePlayer) entity.setPosRaw(position.x, position.y, position.z);
        else entity.setPos(position);
    }
}
