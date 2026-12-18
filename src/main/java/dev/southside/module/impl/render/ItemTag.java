package dev.southside.module.impl.render;

import cc.polyfrost.oneconfig.config.options.impl.Slider;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.southside.event.events.RenderWorldOverlayEvent;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.orbit.EventHandler;
import dev.southside.utils.EnchantmentUtil;
import dev.southside.utils.render.WorldToScreen;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

public class ItemTag extends Module {
   public final Slider scale = new Slider("Scale", 0.8F, 0.2F, 3.0F, 0.1F);
   public final Slider mergeRadius = new Slider("Merge Radius", 1.0F, 0.0F, 5.0F, 0.5F);
   public final Slider backgroundAlpha = new Slider("Background Alpha", 0.15F, 0.05F, 1.0F, 0.05F);

   public ItemTag() {
      super(Category.Render, "ItemTag", "Display dropped item name tags");
   }

   @EventHandler
   public void onRender(RenderWorldOverlayEvent event) {
      if (mc.level == null || mc.player == null) {
         return;
      }
      for (DroppedItemGroup group : groupDroppedItems(event.getTickDelta())) {
         Vec3 position = group.averagePosition().add(0.0, 0.5, 0.0);
         Vec2 screen = WorldToScreen.getBoxScreenCenter(position.x, position.y, position.z, 0.0, 0.0);
         if (screen != null) {
            drawGroupTag(event.getDrawContext(), screen, group);
         }
      }
   }

   private List<DroppedItemGroup> groupDroppedItems(float tickDelta) {
      List<DroppedItemGroup> groups = new ArrayList<>();
      double radius = mergeRadius.getValue().doubleValue();
      for (Entity entity : mc.level.entitiesForRendering()) {
         if (!(entity instanceof ItemEntity item) || item.isRemoved() || item.getItem().isEmpty()) {
            continue;
         }
         Vec3 position = item.getPosition(tickDelta);
         DroppedItemGroup group = null;
         if (radius > 0.0) {
            for (DroppedItemGroup candidate : groups) {
               if (candidate.averagePosition().distanceToSqr(position) <= radius * radius) {
                  group = candidate;
                  break;
               }
            }
         }
         if (group == null) {
            group = new DroppedItemGroup();
            groups.add(group);
         }
         group.add(item.getItem(), position);
      }
      return groups;
   }

   private void drawGroupTag(GuiGraphics context, Vec2 position, DroppedItemGroup group) {
      List<TagLine> lines = group.buildLines();
      int textWidth = 0;
      for (TagLine line : lines) {
         textWidth = Math.max(textWidth, mc.font.width(line.text()));
      }
      if (textWidth <= 0) {
         return;
      }
      int width = textWidth + 8;
      int height = 11 * lines.size() + 4;
      int left = -width / 2;
      int top = -(height + 2);
      var matrices = context.pose();
      matrices.pushMatrix();
      try {
         matrices.translate(position.x, position.y);
         float tagScale = scale.getValue().floatValue();
         matrices.scale(tagScale, tagScale);
         int alpha = (int)(Mth.clamp(backgroundAlpha.getValue().floatValue(), 0.0F, 1.0F) * 255.0F);
         context.fill(left, top, left + width, top + height, alpha << 24);
         int y = top + 2;
         for (TagLine line : lines) {
            int x = left + (width - mc.font.width(line.text())) / 2;
            context.drawString(mc.font, line.text(), x, y, line.color(), true);
            y += 11;
         }
      } finally {
         matrices.popMatrix();
      }
   }

   private static int getItemColor(ItemStack stack) {
      if (stack.is(Items.DIAMOND)) {
         return -10308865;
      }
      if (stack.is(Items.EMERALD) || stack.is(Items.SLIME_BALL)) {
         return -10099826;
      }
      boolean godWeapon = stack.getHoverName().getString().contains("一刀")
         || stack.getComponents().toString().contains("一刀")
         || stack.is(Items.GOLDEN_AXE) && EnchantmentUtil.getLevel(Enchantments.SHARPNESS, stack) > 100;
      if (godWeapon || stack.is(Items.ENCHANTED_GOLDEN_APPLE)) {
         return -9101;
      }
      return stack.is(Items.END_CRYSTAL) ? -4027393 : -1;
   }

   private static final class DroppedItemGroup {
      private double sumX;
      private double sumY;
      private double sumZ;
      private int sampleCount;
      private final Map<String, ItemCount> entries = new LinkedHashMap<>();

      void add(ItemStack stack, Vec3 position) {
         sumX += position.x;
         sumY += position.y;
         sumZ += position.z;
         sampleCount++;
         String name = stack.getHoverName().getString();
         int color = getItemColor(stack);
         ItemCount entry = entries.computeIfAbsent(name, ignored -> new ItemCount(name, color));
         entry.count += stack.getCount();
         if (entry.color == -1 && color != -1) {
            entry.color = color;
         }
      }

      Vec3 averagePosition() {
         return sampleCount == 0 ? Vec3.ZERO : new Vec3(sumX / sampleCount, sumY / sampleCount, sumZ / sampleCount);
      }

      List<TagLine> buildLines() {
         List<TagLine> lines = new ArrayList<>();
         for (ItemCount entry : entries.values()) {
            lines.add(new TagLine(entry.count + "x " + entry.name, entry.color));
         }
         return lines;
      }
   }

   private static final class ItemCount {
      private final String name;
      private int count;
      private int color;

      ItemCount(String name, int color) {
         this.name = name;
         this.color = color;
      }
   }

   private record TagLine(String text, int color) {}
}
