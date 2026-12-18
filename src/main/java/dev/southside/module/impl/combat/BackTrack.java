package dev.southside.module.impl.combat;

import cc.polyfrost.oneconfig.renderer.font.Fonts;
import dev.southside.Southside;
import dev.southside.orbit.EventHandler;
import dev.southside.event.events.Render2DEvent;
import dev.southside.event.events.RotationAppliedEvent;
import dev.southside.event.events.Render3DEvent;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.manager.ServerPacketManager;
import dev.southside.render.Render3D;
import java.awt.Color;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.world.phys.AABB;

public class BackTrack extends Module {
   private boolean backtracking;

   public BackTrack() {
      super(Category.Combat, "BackTrack");
   }

   public void flushQueuedPackets() {
      if (!Velocity.velocityHeld) {
         ServerPacketManager.reset();
      }
   }

   @EventHandler
   public void onPreInputTick(RotationAppliedEvent event) {
      if (KillAura.target instanceof RemotePlayer target
         && minecraftClient.player != null
         && minecraftClient.player.position().distanceTo(target.position()) <= 4.7
         && Southside.INSTANCE.getModuleManager().getModuleByClass(KillAura.class).canAttackThroughRaycast(KillAura.target)) {
         if (!this.backtracking) {
            ServerPacketManager.setup();
            this.backtracking = true;
         }
         return;
      }
      if (this.backtracking) {
         this.backtracking = false;
         this.flushQueuedPackets();
      }
   }

   @EventHandler
   public void onRender3D(Render3DEvent event) {
      if (this.backtracking && ServerPacketManager.deSyncing && KillAura.target != null) {
         AABB bounds = KillAura.target.dimensions.makeBoundingBox(KillAura.target.position());
         Render3D.lineBatch.addBoxEdges(bounds, Color.BLUE);
      }
   }

   @EventHandler
   public void onGameRendererRender(Render2DEvent event) {
      if (this.backtracking && ServerPacketManager.deSyncing && KillAura.target != null && minecraftClient.player != null) {
         NanoVGHelper renderer = NanoVGHelper.INSTANCE;
         renderer.setupAndDraw(true, context -> renderTrackingHud(renderer, context));
      }
   }

   private static void renderTrackingHud(NanoVGHelper renderer, long context) {
      double distance = minecraftClient.player.position().distanceTo(KillAura.target.position());
      String message = "Tracking Ticks: 0 | dist: " + distance;
      float textWidth = renderer.getTextWidth(context, message, 8.0F, Fonts.REGULAR);
      float x = ((float)minecraftClient.getWindow().getGuiScaledWidth() - textWidth) / 2.0F;
      float y = (float)minecraftClient.getWindow().getGuiScaledHeight() / 2.0F + 50.0F;
      renderer.drawTextWithFormatting(context, message, x, y, Color.YELLOW.getRGB(), 8.0F, Fonts.REGULAR);
   }
}
