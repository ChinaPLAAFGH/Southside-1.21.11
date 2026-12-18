package dev.southside.module.impl.render;

import cc.polyfrost.oneconfig.config.core.OneColor;
import cc.polyfrost.oneconfig.config.options.impl.Color;
import cc.polyfrost.oneconfig.config.options.impl.Dropdown;
import cc.polyfrost.oneconfig.config.options.impl.Slider;
import dev.southside.Southside;
import dev.southside.event.events.Render3DEvent;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.orbit.EventHandler;
import dev.southside.render.Render3D;
import dev.southside.utils.world.LoadedBlockEntities;
import dev.southside.world.ChestTracker;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.AABB;

public class ChestESP extends Module {
   public final Dropdown mode = new Dropdown("Mode", "Both", "Sides", "Lines", "Both");
   public final Slider range = new Slider("Range", 64.0, 30.0, 256.0, 1.0);
   public final Color unOpenedColorSides = new Color("UnOpened Color Sides", new OneColor(43, 248, 54, 45));
   public final Color openedColorSides = new Color("Opened Color Sides", new OneColor(248, 48, 34, 45));
   public final Color unOpenedColorLine = new Color("UnOpened Color Line", new OneColor(43, 248, 54, 90));
   public final Color openedColorLine = new Color("Opened Color Line", new OneColor(248, 48, 34, 90));
   public final Color selfStolenColorSides = new Color("Self Stolen Color Sides", new OneColor(210, 80, 100, 45));
   public final Color selfStolenColorLine = new Color("Self Stolen Color Line", new OneColor(210, 80, 100, 90));

   public ChestESP() {
      super(Category.Render, "ChestESP", "视奸附近的箱子");
   }

   @Override
   public void initPostRunnable() {
      super.initPostRunnable();
      hideIf(unOpenedColorLine.getLabel(), () -> mode.isMode("Sides"));
      hideIf(openedColorLine.getLabel(), () -> mode.isMode("Sides"));
   }

   @EventHandler
   public void onRender3D(Render3DEvent event) {
      if (mc.level == null || mc.player == null) {
         return;
      }
      double renderRange = range.getValue().doubleValue();
      double squaredRange = renderRange * renderRange;
      boolean drawLines = mode.isMode("Lines") || mode.isMode("Both");
      boolean drawSides = mode.isMode("Sides") || mode.isMode("Both");
      ChestTracker tracker = Southside.INSTANCE.getChestTracker();
      for (BlockEntity blockEntity : LoadedBlockEntities.all()) {
         if (!(blockEntity instanceof ChestBlockEntity)) {
            continue;
         }
         BlockPos position = blockEntity.getBlockPos();
         if (mc.player.position().distanceToSqr(position.getCenter()) > squaredRange) {
            continue;
         }
         Color lines;
         Color sides;
         if (!tracker.chestPositions.contains(position)) {
            lines = unOpenedColorLine;
            sides = unOpenedColorSides;
         } else if (tracker.openedChestHistory.contains(position)) {
            lines = selfStolenColorLine;
            sides = selfStolenColorSides;
         } else {
            lines = openedColorLine;
            sides = openedColorSides;
         }
         AABB bounds = new AABB(position);
         if (drawLines) {
            Render3D.boxLines(bounds, lines.getValue().toJavaColor());
         }
         if (drawSides) {
            Render3D.boxSides(bounds, sides.getValue().toJavaColor());
         }
      }
   }
}
