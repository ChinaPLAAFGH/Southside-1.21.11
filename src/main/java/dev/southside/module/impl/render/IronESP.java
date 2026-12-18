package dev.southside.module.impl.render;

import cc.polyfrost.oneconfig.config.core.OneColor;
import cc.polyfrost.oneconfig.config.options.impl.Slider;
import cc.polyfrost.oneconfig.config.options.impl.Switch;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.southside.event.events.RenderWorldOverlayEvent;
import dev.southside.event.events.Render3DEvent;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.orbit.EventHandler;
import dev.southside.render.Render3D;
import dev.southside.utils.render.WorldToScreen;
import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

public class IronESP extends Module {
   private static final Set<Block> IRON_BLOCKS =
      Set.of(Blocks.IRON_ORE, Blocks.DEEPSLATE_IRON_ORE, Blocks.RAW_IRON_BLOCK, Blocks.IRON_BLOCK);

   public final Slider range = new Slider("Range", 32, 16, 64, 1);
   public final Switch boxLines = new Switch("Box Lines", true);
   public final Switch boxSides = new Switch("Box Sides", true);
   public final Switch tag = new Switch("Tag", true);
   public final cc.polyfrost.oneconfig.config.options.impl.Color lineColor =
      new cc.polyfrost.oneconfig.config.options.impl.Color("Line Color", new OneColor(255, 255, 255, 200));
   public final cc.polyfrost.oneconfig.config.options.impl.Color sideColor =
      new cc.polyfrost.oneconfig.config.options.impl.Color("Side Color", new OneColor(255, 255, 255, 50));

   private final List<OreLabel> labels = new ArrayList<>();

   public IronESP() {
      super(Category.Render, "IronESP", "铁矿石透视");
   }

   @EventHandler
   public void onRender3D(Render3DEvent event) {
      if (mc.level == null || mc.player == null) {
         return;
      }
      labels.clear();
      int renderRange = range.getValue().intValue();
      int squaredRange = renderRange * renderRange;
      Vec3 playerPosition = mc.player.position();
      ChunkPos playerChunk = mc.player.chunkPosition();
      int chunkRadius = (renderRange >> 4) + 1;
      Color lines = boxLines.getValue() ? lineColor.getValue().toJavaColor() : null;
      Color sides = boxSides.getValue() ? sideColor.getValue().toJavaColor() : null;
      for (int chunkX = playerChunk.x - chunkRadius; chunkX <= playerChunk.x + chunkRadius; chunkX++) {
         for (int chunkZ = playerChunk.z - chunkRadius; chunkZ <= playerChunk.z + chunkRadius; chunkZ++) {
            if (!mc.level.getChunkSource().hasChunk(chunkX, chunkZ)) {
               continue;
            }
            LevelChunk chunk = mc.level.getChunk(chunkX, chunkZ);
            LevelChunkSection[] sections = chunk.getSections();
            for (int sectionIndex = 0; sectionIndex < sections.length; sectionIndex++) {
               LevelChunkSection section = sections[sectionIndex];
               if (!section.hasOnlyAir()) {
                  scanSection(section, chunkX << 4, chunk.getMinY() + (sectionIndex << 4),
                     chunkZ << 4, playerPosition, squaredRange, lines, sides);
               }
            }
         }
      }
   }

   private void scanSection(LevelChunkSection section, int startX, int startY, int startZ,
                            Vec3 playerPosition, int squaredRange, Color lines, Color sides) {
      for (int localX = 0; localX < 16; localX++) {
         for (int localY = 0; localY < 16; localY++) {
            for (int localZ = 0; localZ < 16; localZ++) {
               Block block = section.getBlockState(localX, localY, localZ).getBlock();
               if (!IRON_BLOCKS.contains(block)) {
                  continue;
               }
               int x = startX + localX;
               int y = startY + localY;
               int z = startZ + localZ;
               double offsetX = x + 0.5 - playerPosition.x;
               double offsetY = y + 0.5 - playerPosition.y;
               double offsetZ = z + 0.5 - playerPosition.z;
               if (offsetX * offsetX + offsetY * offsetY + offsetZ * offsetZ > squaredRange) {
                  continue;
               }
               BlockPos position = new BlockPos(x, y, z);
               AABB bounds = new AABB(position);
               if (lines != null) {
                  Render3D.boxLines(bounds, lines);
               }
               if (sides != null) {
                  Render3D.boxSides(bounds, sides);
               }
               if (tag.getValue()) {
                  labels.add(new OreLabel(position, getBlockDisplayName(block)));
               }
            }
         }
      }
   }

   private static String getBlockDisplayName(Block block) {
      if (block == Blocks.DEEPSLATE_IRON_ORE) {
         return "深层铁矿";
      }
      if (block == Blocks.RAW_IRON_BLOCK) {
         return "粗铁块";
      }
      return block == Blocks.IRON_BLOCK ? "铁块" : "铁矿";
   }

   @EventHandler
   public void onRender2D(RenderWorldOverlayEvent event) {
      if (mc.level == null || mc.player == null || !tag.getValue()) {
         return;
      }
      GuiGraphics context = event.getDrawContext();
      for (OreLabel label : labels) {
         Vec3 position = label.position.getCenter().add(0.0, 0.5, 0.0);
         Vec2 screenPosition = WorldToScreen.getBoxScreenCenter(position.x, position.y, position.z, 0.0, 0.0);
         if (screenPosition == null) {
            continue;
         }
         int width = mc.font.width(label.text);
         var matrices = context.pose();
         matrices.pushMatrix();
         try {
            matrices.translate(screenPosition.x, screenPosition.y);
            matrices.scale(0.8F, 0.8F);
            context.fill(-width / 2 - 3, -12, width / 2 + 3, 3, 0x66000000);
            context.drawString(mc.font, Component.literal(label.text), -width / 2, -9, -1, true);
         } finally {
            matrices.popMatrix();
         }
      }
   }

   private record OreLabel(BlockPos position, String text) {
   }
}
