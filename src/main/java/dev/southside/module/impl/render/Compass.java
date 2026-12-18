package dev.southside.module.impl.render;

import cc.polyfrost.oneconfig.config.options.impl.Switch;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat.Mode;
import com.mojang.math.Axis;
import dev.southside.event.events.PlayerTickEvent;
import dev.southside.event.events.Render2DEvent;
import dev.southside.event.events.Render3DEvent;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.orbit.EventHandler;
import dev.southside.utils.render.DeferredGuiLayer;
import dev.southside.utils.render.MultisampleFramebuffer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Items;
import org.joml.Matrix4f;

public class Compass extends Module {
   public final Switch compassOnly = new Switch("Compass Only", true);
   public final Switch noPlayerOnly = new Switch("No Player Only", true);
   private boolean hasCompass;
   private BlockPos spawnPosition;
   private float interpolatedYaw;
   private double interpolatedX;
   private double interpolatedZ;
   private MultisampleFramebuffer pointerFramebuffer;

   public Compass() {
      super(Category.Render, "Compass");
   }

   @EventHandler
   public void onRender3D(Render3DEvent event) {
      if (mc.player != null && mc.level != null) {
         interpolatedX = Mth.lerp(event.tickDelta, mc.player.xOld, mc.player.getX());
         interpolatedZ = Mth.lerp(event.tickDelta, mc.player.zOld, mc.player.getZ());
         interpolatedYaw = Mth.lerp(event.tickDelta, mc.player.yBobO, mc.player.yBob);
      }
   }

   @EventHandler
   public void onPlayerTick(PlayerTickEvent event) {
      if (mc.player == null || mc.level == null) {
         hasCompass = false;
         spawnPosition = null;
         return;
      }
      spawnPosition = mc.level.getRespawnData().pos().immutable();
      hasCompass = false;
      if (!compassOnly.getValue()) return;
      for (int slot = 0; slot < mc.player.getInventory().getContainerSize(); slot++) {
         if (mc.player.getInventory().getItem(slot).is(Items.COMPASS)) {
            hasCompass = true;
            break;
         }
      }
   }

   @EventHandler
   public void onRender(Render2DEvent event) {
      if (mc.player == null || mc.level == null || spawnPosition == null || compassOnly.getValue() && !hasCompass
         || noPlayerOnly.getValue() && (mc.level.players().size() > 1 || mc.level.players().size() == 1 && mc.level.players().getFirst() != mc.player)) {
         return;
      }
      float angle = (float)(Math.toDegrees(Math.atan2(spawnPosition.getZ() - interpolatedZ,
         spawnPosition.getX() - interpolatedX)) - 90.0 - interpolatedYaw);
      float centerX = mc.getWindow().getGuiScaledWidth() / 2.0F;
      float centerY = mc.getWindow().getGuiScaledHeight() / 2.0F;
      // The tip rotates at radius 45; keep a fixed-size layer with room for antialiasing.
      // Local coordinates retain the half-pixel center at odd GUI sizes.
      int left = (int)Math.floor(centerX) - 48;
      int top = (int)Math.floor(centerY) - 48;
      DeferredGuiLayer.submit(event.getDrawContext(), left, top, 96, 96, consumers -> {
         if (pointerFramebuffer == null) {
            pointerFramebuffer = new MultisampleFramebuffer(Math.min(16, MultisampleFramebuffer.MAX_SAMPLES));
         }
         MultisampleFramebuffer.runWithMsaa(pointerFramebuffer,
            () -> drawPointer(new PoseStack(), centerX - left, centerY - top, angle));
      });
   }

   private void drawPointer(PoseStack matrices, float centerX, float centerY, float angle) {
      matrices.pushPose();
      try {
         matrices.translate(centerX, centerY, 0.0F);
         matrices.mulPose(Axis.ZP.rotationDegrees(angle));
         matrices.translate(-centerX, -centerY, 0.0F);
         Matrix4f matrix = matrices.last().pose();
         float top = centerY - 45.0F;
         BufferBuilder buffer = Tesselator.getInstance().begin(Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
         buffer.addVertex(matrix, centerX, top, 0.0F).setColor(-1);
         buffer.addVertex(matrix, centerX - 5.0F, top + 10.0F, 0.0F).setColor(-1);
         buffer.addVertex(matrix, centerX, top + 10.0F, 0.0F).setColor(-1);
         buffer.addVertex(matrix, centerX + 5.0F, top + 10.0F, 0.0F).setColor(-1);
         dev.southside.utils.render.ImmediateMeshRenderer.draw(buffer.buildOrThrow(), null, false, false);
      } finally {
         matrices.popPose();
      }
   }
}
