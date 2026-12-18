package dev.southside.mixin.render;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.southside.module.impl.world.EntityEditor;
import java.util.Map;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.CamelRenderState;
import net.minecraft.client.renderer.entity.state.CreeperRenderState;
import net.minecraft.client.renderer.entity.state.DonkeyRenderState;
import net.minecraft.client.renderer.entity.state.IronGolemRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.entity.state.PigRenderState;
import net.minecraft.client.renderer.entity.state.SheepRenderState;
import net.minecraft.client.renderer.entity.state.SkeletonRenderState;
import net.minecraft.client.renderer.entity.state.WolfRenderState;
import net.minecraft.client.renderer.entity.state.ZombieRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityAttachment;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({EntityRenderDispatcher.class})
public abstract class MixinEntityRenderDispatcherEditor {
   @Shadow
   private Map<EntityType<?>, EntityRenderer<?, ?>> renderers;
   @Shadow
   public Camera camera;

   @Unique private final Map<EntityType<?>, net.minecraft.world.entity.Mob> southside$modelEntities = new java.util.HashMap<>();

   @Unique
   private LivingEntityRenderState createReplacementRenderState(Entity source, float partialTick) {
      EntityType<? extends net.minecraft.world.entity.Mob> type = EntityEditor.getModelEntityType();
      var model = southside$modelEntities.get(type);
      if (model == null || model.level() != source.level()) {
         southside$modelEntities.clear();
         model = type.create(source.level(), net.minecraft.world.entity.EntitySpawnReason.LOAD);
         if (model == null) throw new IllegalStateException("Could not create EntityEditor model: " + type);
         southside$modelEntities.put(type, model);
      }
      model.copyPosition(source);
      // Let the vanilla renderer initialize type-specific textures/variants/animation data.
      return (LivingEntityRenderState)((EntityRenderer)getRenderer(model)).createRenderState(model, partialTick);
   }

   @Shadow
   public abstract <T extends Entity> EntityRenderer<? super T, ?> getRenderer(T entity);

   @Unique
   private LivingEntityRenderState renderReplacementEntity(Entity entity, float tickDelta) {
      LivingEntityRenderState renderState = this.createReplacementRenderState(entity, tickDelta);
      renderState.x = Mth.lerp((double)tickDelta, entity.xOld, entity.getX());
      renderState.y = Mth.lerp((double)tickDelta, entity.yOld, entity.getY());
      renderState.z = Mth.lerp((double)tickDelta, entity.zOld, entity.getZ());
      renderState.isInvisible = entity.isInvisible();
      renderState.ageInTicks = (float)entity.tickCount + tickDelta;
      renderState.boundingBoxWidth = entity.getBbWidth();
      renderState.boundingBoxHeight = entity.getBbHeight();
      renderState.eyeHeight = entity.getEyeHeight();
      renderState.distanceToCameraSq = entity.distanceToSqr(Minecraft.getInstance().gameRenderer.getMainCamera().position());
      renderState.isDiscrete = entity.isDiscrete();
      renderState.displayFireAnimation = entity.displayFireAnimation();
      if (entity instanceof LivingEntity livingEntity) {
         renderState.bodyRot = Mth.rotLerp(tickDelta, livingEntity.yBodyRotO, livingEntity.yBodyRot);
         renderState.yRot = Mth.rotLerp(tickDelta, livingEntity.yRotO, livingEntity.getYRot());
         renderState.xRot = Mth.lerp(tickDelta, livingEntity.xRotO, livingEntity.getXRot());
         renderState.scale = livingEntity.getScale();
         renderState.ageScale = 1.0F;
         renderState.isBaby = livingEntity.isBaby();
         renderState.hasRedOverlay = livingEntity.hurtTime > 0;
         renderState.deathTime = (float)livingEntity.deathTime;
         renderState.walkAnimationPos = livingEntity.walkAnimation.position(tickDelta);
         renderState.walkAnimationSpeed = livingEntity.walkAnimation.speed(tickDelta);
         renderState.isInWater = livingEntity.isInWater();
      } else {
         renderState.bodyRot = Mth.rotLerp(tickDelta, entity.yRotO, entity.getYRot());
         renderState.yRot = renderState.bodyRot;
         renderState.xRot = Mth.lerp(tickDelta, entity.xRotO, entity.getXRot());
         renderState.scale = 1.0F;
         renderState.ageScale = 1.0F;
      }

      if (entity instanceof Player playerEntity) {
         String displayName = playerEntity.getGameProfile() != null ? playerEntity.getGameProfile().name() : playerEntity.getDisplayName().getString();

         renderState.nameTag = Component.literal(displayName);
      } else {
         renderState.nameTag = entity.getType().getDescription();
      }

      Vec3 nameLabelPosition = entity.getAttachments().getNullable(EntityAttachment.NAME_TAG, 0, entity.getYRot(tickDelta));
      renderState.nameTagAttachment = nameLabelPosition;
      renderState.lightCoords = this.getRenderer(entity).getPackedLightCoords(entity, tickDelta);
      return renderState;
   }

   @Inject(method = "extractEntity", at = @At("RETURN"), cancellable = true)
   private <E extends Entity> void southside$replaceRenderState(E entity, float partialTick,
      org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<net.minecraft.client.renderer.entity.state.EntityRenderState> ci) {
      if (EntityEditor.shouldReplaceEntity(entity)) {
         ci.setReturnValue(renderReplacementEntity(entity, partialTick));
      }
   }
}
