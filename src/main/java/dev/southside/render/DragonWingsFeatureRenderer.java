package dev.southside.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.southside.Southside;
import dev.southside.module.impl.render.PlayerAppearance;
import java.awt.Color;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

public class DragonWingsFeatureRenderer extends RenderLayer<AvatarRenderState, PlayerModel> {
   public final WingModel wingsModel = new WingModel();
   public static final Identifier WINGS_TEXTURE = Identifier.fromNamespaceAndPath(Southside.NAME.toLowerCase(), "textures/wings/wings.png");

   public void renderWingsModel(PoseStack matrices, MultiBufferSource vertexConsumers, int light) {
      Color wingColor = Color.getHSBColor((float)(System.currentTimeMillis() % 1000L) / 1000.0F, 0.8F, 1.0F);
      VertexConsumer vertices = vertexConsumers.getBuffer(net.minecraft.client.renderer.rendertype.RenderTypes.entityCutoutNoCull(WINGS_TEXTURE));
      float animationPhase = (float)(System.currentTimeMillis() % 1000L) / 1000.0F * (float) Math.PI * 2.0F;
      this.wingsModel.applyWingAnimation(animationPhase);
      matrices.pushPose();
      this.wingsModel.renderToBuffer(matrices, vertices, light, OverlayTexture.NO_OVERLAY, wingColor.getRGB());
      matrices.popPose();
      matrices.pushPose();
      matrices.scale(-1.0F, 1.0F, 1.0F);
      this.wingsModel.renderToBuffer(matrices, vertices, light, OverlayTexture.NO_OVERLAY, wingColor.getRGB());
      matrices.popPose();
   }

   public DragonWingsFeatureRenderer(RenderLayerParent<AvatarRenderState, PlayerModel> context) {
      super(context);
   }

   @Override
   public void submit(PoseStack matrices, net.minecraft.client.renderer.SubmitNodeCollector collector, int light, AvatarRenderState state, float yawDegrees, float pitch) {
      PlayerAppearance appearance = Southside.INSTANCE.getModuleManager().getModuleByClass(PlayerAppearance.class);
      if (appearance.dragonWings.getValue() && appearance.isEnabled() && !state.isInvisible && state.id == Minecraft.getInstance().player.getId()) {
         matrices.pushPose();
         this.getParentModel().body.translateAndRotate(matrices);
         matrices.translate(0.0, 0.1F, 0.125);
         float modelScale = 1.2F;
         matrices.scale(modelScale, modelScale, modelScale);
         float phase = (float)(System.currentTimeMillis() % 1000L) / 1000.0F;
         int color = Color.HSBtoRGB(phase, 0.8F, 1.0F);
         // Queue the phase, not a mutable pose: the world and paper doll may draw at different times.
         Float animationPhase = phase * (float)Math.PI * 2.0F;
         var type = this.wingsModel.renderType(WINGS_TEXTURE);
         collector.submitModel(this.wingsModel, animationPhase, matrices, type, light, OverlayTexture.NO_OVERLAY, color, null, 0, null);
         matrices.scale(-1.0F, 1.0F, 1.0F);
         collector.submitModel(this.wingsModel, animationPhase, matrices, type, light, OverlayTexture.NO_OVERLAY, color, null, 0, null);
         matrices.popPose();
      }
   }

   public void applyWingTransform(PoseStack matrices, Player player, float tickDelta) {
      double modelScale = 1.4;
      float bodyYaw = Mth.rotLerp(tickDelta, player.yBodyRotO, player.yBodyRot);
      matrices.scale((float)(-modelScale), (float)(-modelScale), (float)modelScale);
      matrices.mulPose(Axis.YP.rotationDegrees(180.0F + bodyYaw));
      matrices.translate(0.0, -1.25 / modelScale, 0.0);
      matrices.translate(0.0, 0.0, 0.2 / modelScale);
      if (player.isCrouching()) {
         matrices.translate(0.0, 0.125 / modelScale, 0.0);
      }
   }
}
