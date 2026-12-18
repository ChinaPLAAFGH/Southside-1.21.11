package dev.southside.module.impl.render;

import cc.polyfrost.oneconfig.config.options.impl.Switch;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.southside.event.events.ItemEntityRenderEvent;
import dev.southside.event.events.ItemTransformEvent;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.orbit.EventHandler;
import net.minecraft.client.renderer.block.model.ItemTransform;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import dev.southside.mixininterfaces.EntityRenderStateAccessor;

public class ItemPhysics extends Module {
   public final Switch randomRotation = new Switch("RandomRotation", true);
   private final RandomSource random = RandomSource.createNewThreadLocalInstance();
   private boolean cancelVanillaTransform;

   public ItemPhysics() {
      super(Category.Render, "ItemPhysics");
   }

   @EventHandler
   public void onItemTransform(ItemTransformEvent event) {
      if (cancelVanillaTransform) {
         event.cancel();
      }
   }

   @EventHandler
   public void onItemEntityRender(ItemEntityRenderEvent event) {
      ItemEntityRenderState state = event.renderState;
      if (state == null || state.item.isEmpty()) {
         return;
      }
      ItemStackRenderState item = state.item;
      PoseStack matrices = event.matrixStack;
      boolean flat = item.getModelBoundingBox().getZsize() <= 0.0625;
      boolean previousTransformState = cancelVanillaTransform;
      matrices.pushPose();
      try {
         random.setSeed(state.seed);
         ItemTransform transformation = ((dev.southside.mixin.accessors.ItemLayerRenderStateAccessor)((dev.southside.mixin.accessors.ItemStackRenderStateAccessor)item).southside$firstLayer()).southside$transform();
         applyFlatTransformation(matrices, transformation);
         matrices.translate(0.0F, 0.25F * transformation.scale().y(), 0.0F);
         if (state instanceof EntityRenderStateAccessor accessor
            && accessor.getEntity() instanceof ItemEntity entity && entity.isInWater()) {
            matrices.translate(0.0F, 0.333F, 0.0F);
         }
         matrices.translate(0.0F, 0.001F, 0.0F);
         if (flat) {
            matrices.mulPose(Axis.XP.rotationDegrees(90.0F));
         }
         if (randomRotation.getValue()) {
            Axis axis = flat ? Axis.ZP : Axis.YP;
            matrices.mulPose(axis.rotationDegrees((random.nextFloat() * 2.0F - 1.0F) * 90.0F));
         }
         cancelVanillaTransform = true;
         for (int copy = 0; copy < state.count; copy++) {
            matrices.pushPose();
            try {
               if (copy > 0) {
                  float offsetX = (random.nextFloat() * 2.0F - 1.0F) * 0.15F;
                  float offsetOther = (random.nextFloat() * 2.0F - 1.0F) * 0.15F;
                  matrices.translate(offsetX, flat ? offsetOther : 0.0F, flat ? 0.0F : offsetOther);
               }
               item.submit(matrices, event.vertexConsumerProvider, event.light, OverlayTexture.NO_OVERLAY, state.outlineColor);
            } finally {
               matrices.popPose();
            }
            float spacing = Math.max(random.nextFloat() * 0.0625F, 0.03125F);
            matrices.translate(0.0F, flat ? 0.0F : spacing, flat ? -spacing : 0.0F);
         }
      } finally {
         cancelVanillaTransform = previousTransformState;
         matrices.popPose();
      }
      event.cancel();
   }

   private void applyFlatTransformation(PoseStack matrices, ItemTransform transformation) {
      var translation = new org.joml.Vector3f(transformation.translation());
      translation.y = 0;
      new ItemTransform(transformation.rotation(), translation, transformation.scale(), transformation.rightRotation())
         .apply(false, matrices.last());
   }
}
