package dev.southside.module.impl.render;

import cc.polyfrost.oneconfig.config.options.impl.Slider;
import cc.polyfrost.oneconfig.config.options.impl.Switch;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.southside.event.events.ItemEntityRenderEvent;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.orbit.EventHandler;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;

public class Item2D extends Module {
   public final Slider scale = new Slider("Scale", 1.0F, 0.3F, 3.0F, 0.1F);
   public final Switch bobbing = new Switch("Bobbing", true);

   public Item2D() {
      super(Category.Render, "Item2D", "Render dropped items as flat 2D sprites facing the camera");
   }

   @EventHandler
   public void onItemEntityRender(ItemEntityRenderEvent event) {
      ItemEntityRenderState state = event.renderState;
      if (state == null || state.item.isEmpty()) {
         return;
      }
      ItemStackRenderState item = state.item;
      PoseStack matrices = event.matrixStack;
      Camera camera = mc.gameRenderer.getMainCamera();
      matrices.pushPose();
      try {
         float bob = bobbing.getValue() ? Mth.sin(state.ageInTicks / 10.0F + state.bobOffset) * 0.1F + 0.1F : 0.05F;
         matrices.translate(0.0F, bob + 0.25F * ((dev.southside.mixin.accessors.ItemLayerRenderStateAccessor)((dev.southside.mixin.accessors.ItemStackRenderStateAccessor)item).southside$firstLayer()).southside$transform().scale().y(), 0.0F);
         matrices.mulPose(Axis.YP.rotationDegrees(180.0F - camera.yRot()));
         matrices.mulPose(Axis.XP.rotationDegrees(-camera.xRot()));
         float itemScale = scale.getValue().floatValue();
         matrices.scale(itemScale, itemScale, 0.01F);
         item.submit(matrices, event.vertexConsumerProvider, event.light, OverlayTexture.NO_OVERLAY, state.outlineColor);
      } finally {
         matrices.popPose();
      }
      event.cancel();
   }
}
