package dev.southside.module.impl.render;

import cc.polyfrost.oneconfig.config.options.impl.Slider;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.southside.event.events.RenderWorldOverlayEvent;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.orbit.EventHandler;
import dev.southside.utils.player.SlotUtils;
import dev.southside.utils.render.WorldToScreen;
import dev.southside.utils.world.BlockEntityIterator;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.entity.BedBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

public class BedShow extends Module {
   private static final int DEFENSE_RADIUS = 3;
   private static final int MAX_ITEMS = 12;
   private static final int GRID_COLUMNS = 4;
   private static final int ITEM_SIZE = 16;
   private static final int ITEM_SPACING = 2;
   private static final int PADDING = 4;
   public final Slider searchRadius = new Slider("Search Radius", 18.0F, 6.0F, 48.0F, 1.0F);
   public final Slider scale = new Slider("Scale", 1.0F, 0.5F, 2.5F, 0.05F);
   public final Slider backgroundAlpha = new Slider("Background Alpha", 0.2F, 0.0F, 1.0F, 0.05F);

   public BedShow() {
      super(Category.Render, "BedShow", "显示床防御所用方块");
   }

   @EventHandler
   public void onRender(RenderWorldOverlayEvent event) {
      if (mc.level == null || mc.player == null) {
         return;
      }
      double radius = searchRadius.getValue().doubleValue() + DEFENSE_RADIUS;
      BlockEntityIterator blocks = new BlockEntityIterator();
      while (blocks.hasNext()) {
         if (!(blocks.next() instanceof BedBlockEntity bed)) {
            continue;
         }
         BlockPos head = bed.getBlockPos();
         if (mc.player.distanceToSqr(Vec3.atCenterOf(head)) > radius * radius) {
            continue;
         }
         BlockState state = mc.level.getBlockState(head);
         if (!(state.getBlock() instanceof BedBlock) || state.getValue(BedBlock.PART) != BedPart.HEAD) {
            continue;
         }
         List<ItemStack> items = scanDefenseBlocks(head, state);
         if (items.isEmpty()) {
            continue;
         }
         Vec3 position = Vec3.atCenterOf(head).add(0.0, 0.75, 0.0);
         Vec2 screen = WorldToScreen.getBoxScreenCenter(position.x, position.y, position.z, 0.0, 0.0);
         if (screen != null) {
            drawItemGrid(event.getDrawContext(), screen, items);
         }
      }
   }

   private List<ItemStack> scanDefenseBlocks(BlockPos head, BlockState state) {
      BlockPos foot = head.relative(state.getValue(BedBlock.FACING).getOpposite());
      Set<BlockPos> bedParts = new LinkedHashSet<>(List.of(head, foot));
      Set<BlockPos> defense = new LinkedHashSet<>();
      for (BlockPos part : bedParts) {
         defense.add(part.above());
         for (int x = -DEFENSE_RADIUS; x <= DEFENSE_RADIUS; x++) {
            for (int z = -DEFENSE_RADIUS; z <= DEFENSE_RADIUS; z++) {
               BlockPos position = part.offset(x, 0, z);
               if (!bedParts.contains(position)) {
                  defense.add(position);
               }
            }
         }
      }
      List<ItemStack> items = new ArrayList<>();
      Set<Item> seenItems = new LinkedHashSet<>();
      for (BlockPos position : defense) {
         BlockState block = mc.level.getBlockState(position);
         if (block.isAir() || !SlotUtils.isFullCubeBlock(block.getBlock())) {
            continue;
         }
         Item item = block.getBlock().asItem();
         if (item != Items.AIR && seenItems.add(item)) {
            items.add(new ItemStack(item));
            if (items.size() == MAX_ITEMS) {
               break;
            }
         }
      }
      return items;
   }

   private void drawItemGrid(GuiGraphics context, Vec2 position, List<ItemStack> items) {
      int rows = (items.size() + GRID_COLUMNS - 1) / GRID_COLUMNS;
      int columns = Math.min(GRID_COLUMNS, items.size());
      int width = columns * ITEM_SIZE + (columns - 1) * ITEM_SPACING + PADDING * 2;
      int height = rows * ITEM_SIZE + (rows - 1) * ITEM_SPACING + PADDING * 2;
      int left = -width / 2;
      int top = -(height + 2);
      var matrices = context.pose();
      matrices.pushMatrix();
      try {
         matrices.translate(position.x, position.y);
         float itemScale = scale.getValue().floatValue();
         matrices.scale(itemScale, itemScale);
         int alpha = (int)(Mth.clamp(backgroundAlpha.getValue().floatValue(), 0.0F, 1.0F) * 255.0F);
         context.fill(left, top, left + width, top + height, alpha << 24);
         for (int index = 0; index < items.size(); index++) {
            ItemStack item = items.get(index).copy();
            if (item.isEmpty()) {
               continue;
            }
            item.setCount(1);
            int x = left + PADDING + index % GRID_COLUMNS * (ITEM_SIZE + ITEM_SPACING);
            int y = top + PADDING + index / GRID_COLUMNS * (ITEM_SIZE + ITEM_SPACING);
            context.renderItem(item, x, y);
            if (mc.font != null) {
               context.renderItemDecorations(mc.font, item, x, y);
            }
         }
      } finally {
         matrices.popMatrix();
      }
   }
}
