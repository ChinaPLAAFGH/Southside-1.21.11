package dev.southside.mixin.entity;
import dev.southside.utils.raytrace.*;
import dev.southside.utils.rotation.RotationUtils;
import dev.southside.utils.types.Rotation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.*;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
@Mixin(LocalPlayer.class)
public abstract class MixinPlayerRaycast {
   @Redirect(
      method = {"Lnet/minecraft/client/player/LocalPlayer;pick(Lnet/minecraft/world/entity/Entity;DDF)Lnet/minecraft/world/phys/HitResult;"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/world/entity/Entity;pick(DFZ)Lnet/minecraft/world/phys/HitResult;"
      )
   )
   private static HitResult redirectFindCrosshairTarget(Entity entity, double range, float tickDelta, boolean includeFluids) {
      if (entity != Minecraft.getInstance().player) {
         return entity.pick(range, tickDelta, includeFluids);
      }
      Rotation rotation = RotationUtils.getRotation();
      if (rotation == null) {
         rotation = new Rotation(entity.getViewYRot(tickDelta), entity.getViewXRot(tickDelta));
      }
      Entity cameraEntity = RayCastUtils.client.getCameraEntity();
      if (cameraEntity == null) {
         return null;
      }
      Vec3 cameraPosition = RayCastUtils.client.player.getEyePosition(tickDelta);
      float cosYaw = Mth.cos(-rotation.yaw * (float) (Math.PI / 180.0));
      float sinYaw = Mth.sin(-rotation.yaw * (float) (Math.PI / 180.0));
      float cosPitch = Mth.cos(rotation.pitch * (float) (Math.PI / 180.0));
      float sinPitch = Mth.sin(rotation.pitch * (float) (Math.PI / 180.0));
      Vec3 direction = new Vec3(sinYaw * cosPitch, -sinPitch, cosYaw * cosPitch);
      Vec3 end = cameraPosition.add(direction.x * range, direction.y * range, direction.z * range);
      Fluid fluidHandling = includeFluids ? Fluid.ANY : Fluid.NONE;
      return RayCastUtils.client.level.clip(
         new ClipContext(cameraPosition, end, Block.OUTLINE, fluidHandling, cameraEntity)
      );
   }

}
