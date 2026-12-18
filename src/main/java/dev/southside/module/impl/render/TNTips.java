package dev.southside.module.impl.render;

import cc.polyfrost.oneconfig.config.options.impl.Slider;
import cc.polyfrost.oneconfig.config.options.impl.Switch;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.southside.event.Stage;
import dev.southside.event.events.RenderWorldOverlayEvent;
import dev.southside.event.events.SetWorldEvent;
import dev.southside.event.events.TickEvent;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.orbit.EventHandler;
import dev.southside.utils.render.WorldToScreen;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

public class TNTips extends Module {
   private static final int WARNING_DURATION_TICKS = 40;
   public final Switch tntWarning = new Switch("TNT Warning", true);
   public final Slider warningRange = new Slider("Warning Range", 30.0F, 1.0F, 10.0F, 1.0F);
   public final Switch warningSound = new Switch("Warning Sound", true);
   public final Switch tntCountdown = new Switch("TNT Countdown", true);
   public final Slider countdownScale = new Slider("Countdown Scale", 1.5F, 0.5F, 5.0F, 0.1F);
   private int warningTicks;
   private final Set<Integer> warnedTntIds = new HashSet<>();

   public TNTips() {
      super(Category.Render, "TNTips", "TNT warning & countdown");
   }

   @Override
   public void initPostRunnable() {
      super.initPostRunnable();
      addDependency(warningRange.getLabel(), tntWarning.getLabel());
      addDependency(warningSound.getLabel(), tntWarning.getLabel());
      addDependency(countdownScale.getLabel(), tntCountdown.getLabel());
   }

   @Override
   public void onEnable() {
      resetWarnings();
   }

   @EventHandler
   public void onSetWorld(SetWorldEvent event) {
      resetWarnings();
   }

   private void resetWarnings() {
      warningTicks = 0;
      warnedTntIds.clear();
   }

   @EventHandler
   public void onTick(TickEvent event) {
      if (event.getState() != Stage.PRE || mc.level == null || mc.player == null) {
         return;
      }
      if (warningTicks > 0) {
         warningTicks--;
      }
      if (!tntWarning.getValue()) {
         return;
      }
      double range = warningRange.getValue().doubleValue();
      warnedTntIds.removeIf(id -> mc.level.getEntity(id) == null);
      for (Entity entity : mc.level.entitiesForRendering()) {
         if (entity instanceof PrimedTnt && mc.player.distanceToSqr(entity) <= range * range
            && warnedTntIds.add(entity.getId())) {
            warningTicks = WARNING_DURATION_TICKS;
            if (warningSound.getValue()) {
               mc.player.playSound(SoundEvents.BELL_BLOCK, 1.0F, 1.0F);
            }
         }
      }
   }

   @EventHandler
   public void onRender(RenderWorldOverlayEvent event) {
      if (mc.level == null || mc.player == null) {
         return;
      }
      GuiGraphics context = event.getDrawContext();
      if (tntWarning.getValue() && warningTicks > 0) {
         drawWarning(context);
      }
      if (tntCountdown.getValue()) {
         for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity instanceof PrimedTnt tnt) {
               drawCountdown(context, event.getTickDelta(), tnt);
            }
         }
      }
   }

   private void drawCountdown(GuiGraphics context, float tickDelta, PrimedTnt tnt) {
      Vec3 position = tnt.getPosition(tickDelta).add(0.0, tnt.getBbHeight() + 0.5, 0.0);
      Vec2 screen = WorldToScreen.getBoxScreenCenter(position.x, position.y, position.z, 0.0, 0.0);
      if (screen == null) {
         return;
      }
      float seconds = tnt.getFuse() / 20.0F;
      String text = String.format("%.1fs", seconds);
      int color = seconds > 2.0F ? 0xFF55FF55 : seconds > 1.0F ? 0xFFFFFF55 : 0xFFFF5555;
      var matrices = context.pose();
      matrices.pushMatrix();
      try {
         matrices.translate(screen.x, screen.y);
         float scale = countdownScale.getValue().floatValue();
         matrices.scale(scale, scale);
         int width = mc.font.width(text);
         int left = -width / 2;
         context.fill(left - 3, -11, left + width + 3, 2, 0x80000000);
         context.drawString(mc.font, text, left, -9, color, true);
      } finally {
         matrices.popMatrix();
      }
   }

   private void drawWarning(GuiGraphics context) {
      String text = "TNT is coming!!!";
      int alpha = (int)(Math.min(1.0F, warningTicks / 10.0F) * 255.0F);
      var matrices = context.pose();
      matrices.pushMatrix();
      try {
         matrices.translate(mc.getWindow().getGuiScaledWidth() / 2.0F, mc.getWindow().getGuiScaledHeight() / 4.0F);
         matrices.scale(4.0F, 4.0F);
         int left = -mc.font.width(text) / 2;
         int top = -9 / 2;
         context.drawString(mc.font, text, left + 1, top + 1, alpha << 24 | 0x3F1515, false);
         context.drawString(mc.font, text, left, top, alpha << 24 | 0xFF5555, false);
      } finally {
         matrices.popMatrix();
      }
   }
}
