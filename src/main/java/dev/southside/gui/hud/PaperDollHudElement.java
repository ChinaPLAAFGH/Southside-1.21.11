package dev.southside.gui.hud;

import cc.polyfrost.oneconfig.config.options.impl.Switch;
import cc.polyfrost.oneconfig.hud.Hud;
import cc.polyfrost.oneconfig.libs.universal.UMatrixStack;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;

public final class PaperDollHudElement extends Hud {
   private static final float WIDTH = 64.0F;
   private static final float HEIGHT = 60.0F;
   private static final Quaternionf GUI_ROTATION = new Quaternionf()
      .rotationZ(Mth.PI).rotateX(-10.0F * Mth.DEG_TO_RAD);

   public final Switch alwaysShow = new Switch("Always Show", true);


   public PaperDollHudElement() {
      super(8.0F, 28.0F);
      resetPosition();
   }

   @Override
   public void draw(GuiGraphics context, UMatrixStack matrices, float x, float y, float scale, boolean preview) {
      LocalPlayer player = client.player;
      if (client.level == null || player == null || player.isSpectator() || !player.isAlive() || player.isSleeping()) {
         return;
      }
      if (!preview && (client.options.hideGui || !alwaysShow.getValue() && !isActive(player))) {
         return;
      }
      if (!(client.getEntityRenderDispatcher().getRenderer(player) instanceof AvatarRenderer renderer)) {
         return;
      }

      float tickDelta = client.getDeltaTracker().getGameTimeDeltaPartialTick(false);
      AvatarRenderState renderState = new AvatarRenderState();
      renderer.extractRenderState(player, renderState, tickDelta);
      float lean = renderState.isFallFlying ? renderState.fallFlyingScale() : renderState.swimAmount;
      float bodyYaw = Mth.rotLerp(tickDelta, player.yBodyRotO, player.yBodyRot);
      // Adjust only the preview state so the doll faces a fixed camera while its head and limbs move.
      renderState.bodyRot = 205.0F + 40.0F * lean;
      renderState.yRot = Mth.clamp(Mth.wrapDegrees(player.getViewYRot(tickDelta) - bodyYaw), -60.0F, 60.0F);
      renderState.xRot = Mth.clamp(player.getViewXRot(tickDelta), -65.0F, 65.0F) * (1.0F - lean);
      renderState.shouldApplyFlyingYRot = false;
      renderState.nameTag = null;
      renderState.scoreText = null;
      renderState.isInvisible = false;
      renderState.isInvisibleToPlayer = false;
      renderState.outlineColor = 0;
      renderState.lightCoords = LightTexture.FULL_BRIGHT;

      float modelScale = 24.0F * scale / renderState.scale;
      float centerX = x + (WIDTH / 2.0F + (renderState.isVisuallySwimming ? 0.0F : 18.0F * lean)) * scale;
      float feetY = y + (HEIGHT - 5.0F - 22.0F * lean) * scale;
      int x0 = (int)Math.floor(x);
      int y0 = (int)Math.floor(y);
      int x1 = (int)Math.ceil(x + WIDTH * scale);
      int y1 = (int)Math.ceil(y + HEIGHT * scale);
      org.joml.Vector3f translation = new org.joml.Vector3f(
         (centerX - (x0 + x1) * 0.5F) / modelScale,
         (feetY - (y0 + y1) * 0.5F) / modelScale, 0);
      context.submitEntityRenderState(renderState, modelScale, translation,
         new Quaternionf(GUI_ROTATION), null, x0, y0, x1, y1);
   }

   private static boolean isActive(LocalPlayer player) {
      return player.walkAnimation.isMoving() || player.isSprinting() || player.isCrouching()
         || player.isSwimming() || player.isFallFlying() || !player.onGround() || player.isUsingItem() || player.swinging;
   }

   @Override
   public float getWidth(float scale, boolean preview) {
      return WIDTH * scale;
   }

   @Override
   public float getHeight(float scale, boolean preview) {
      return HEIGHT * scale;
   }
}
