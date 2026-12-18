package dev.southside.module.impl.render;

import cc.polyfrost.oneconfig.config.core.OneColor;
import cc.polyfrost.oneconfig.config.options.impl.Dropdown;
import cc.polyfrost.oneconfig.config.options.impl.Slider;
import dev.southside.event.events.Render3DEvent;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.orbit.EventHandler;
import dev.southside.render.Render3D;
import java.awt.Color;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;

public class ItemHighlight extends Module {
   public final Dropdown mode = new Dropdown("Mode", "Both", "Sides", "Lines", "Both");
   public final cc.polyfrost.oneconfig.config.options.impl.Color colorSides =
      new cc.polyfrost.oneconfig.config.options.impl.Color("Color Sides", new OneColor(43, 248, 54, 45));
   public final cc.polyfrost.oneconfig.config.options.impl.Color colorLine =
      new cc.polyfrost.oneconfig.config.options.impl.Color("Color Line", new OneColor(43, 248, 54, 90));
   public final Slider radius = new Slider("Radius", 32, 8, 64, 1);

   public ItemHighlight() {
      super(Category.Render, "ItemHighlight");
   }

   @EventHandler
   public void onRender3D(Render3DEvent event) {
      if (mc.player == null || mc.level == null || !(mc.player.getMainHandItem().getItem() instanceof BlockItem heldItem)) {
         return;
      }
      Block heldBlock = heldItem.getBlock();
      BlockPos center = mc.player.blockPosition();
      int searchRadius = radius.getValue().intValue();
      String selectedMode = mode.getMode();
      Color sides = "Lines".equals(selectedMode) ? null : colorSides.getValue().toJavaColor();
      Color lines = "Sides".equals(selectedMode) ? null : colorLine.getValue().toJavaColor();
      int minX = center.getX() - searchRadius, maxX = center.getX() + searchRadius;
      int minY = Math.max(mc.level.getMinY(), center.getY() - searchRadius);
      int maxY = Math.min(mc.level.getMaxY(), center.getY() + searchRadius);
      int minZ = center.getZ() - searchRadius, maxZ = center.getZ() + searchRadius;
      if (minY > maxY) return;
      Predicate<BlockState> matches = state -> state.is(heldBlock);
      var chunks = mc.level.getChunkSource();
      for (int cx = minX >> 4; cx <= (maxX >> 4); cx++) {
         for (int cz = minZ >> 4; cz <= (maxZ >> 4); cz++) {
            var chunk = chunks.getChunkNow(cx, cz);
            if (chunk == null) continue;
            for (int sy = minY >> 4; sy <= (maxY >> 4); sy++) {
               var section = chunk.getSection(chunk.getSectionIndexFromSectionY(sy));
               if (section.hasOnlyAir() || !section.maybeHas(matches)) continue;
               drawSection(section, heldBlock, sides, lines,
                  Math.max(minX, cx << 4), Math.min(maxX, (cx << 4) + 15),
                  Math.max(minY, sy << 4), Math.min(maxY, (sy << 4) + 15),
                  Math.max(minZ, cz << 4), Math.min(maxZ, (cz << 4) + 15));
            }
         }
      }
   }

   private static void drawSection(LevelChunkSection section, Block block, Color sides, Color lines,
                                   int minX, int maxX, int minY, int maxY, int minZ, int maxZ) {
      for (int y = minY; y <= maxY; y++) {
         for (int z = minZ; z <= maxZ; z++) {
            for (int x = minX; x <= maxX; x++) {
               if (!section.getBlockState(x & 15, y & 15, z & 15).is(block)) continue;
               AABB bounds = new AABB(x, y, z, x + 1, y + 1, z + 1);
               if (sides != null) Render3D.boxSides(bounds, sides);
               if (lines != null) Render3D.boxLines(bounds, lines);
            }
         }
      }
   }
}
