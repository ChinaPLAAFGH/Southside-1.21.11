package dev.southside.gui.hud;

import cc.polyfrost.oneconfig.config.options.impl.Switch;
import cc.polyfrost.oneconfig.libs.universal.UMatrixStack;
import dev.southside.module.impl.world.Scaffold;
import dev.southside.utils.player.SlotUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public class ItemCounterHudElement extends LayoutHud<ItemCounterHudElement.Panel> {
   private static final int INVENTORY_SLOTS = 36;
   private static final int PADDING = 5;
   private static final int ROW_HEIGHT = 20;
   private static final int NAME_X = 27;
   private static final int COUNT_GAP = 10;

   public final Switch diamond = new Switch("Diamond", true);
   public final Switch emerald = new Switch("Emerald", true);
   public final Switch ironIngot = new Switch("Iron Ingot", true);
   public final Switch goldIngot = new Switch("Gold Ingot", true);
   public final Switch mushroomStew = new Switch("Mushroom Stew", true);
   public final Switch scaffoldBlocks = new Switch("Scaffold Blocks", true);
   public final Switch godItems = new Switch("God Items", false);
   public final Switch hideZeroCount = new Switch("Hide Zero Count", false);

   public ItemCounterHudElement(float x, float y, float scale) {
      super(x, y, 1, scale);
   }

   @Override
   public float getWidth(float scale, boolean preview) {
      if (client.font == null) {
         return 140.0F * scale;
      }
      return isFullyConfigured() ? layout(preview).width() * scale : 180.0F * scale;
   }

   @Override
   public float getHeight(float scale, boolean preview) {
      if (client.font == null) {
         return 20.0F * scale;
      }
      return isFullyConfigured() ? layout(preview).height() * scale : 70.0F * scale;
   }

   @Override
   public void draw(GuiGraphics context, UMatrixStack matrixStack, float x, float y, float scale, boolean preview) {
      if (client.font == null || !isFullyConfigured()) {
         return;
      }

      Panel panel = layout(preview);
      var entries = panel.entries();
      if (entries.isEmpty()) {
         return;
      }

      float panelWidth = panel.width();
      float panelHeight = panel.height();
      var matrices = context.pose();
      matrices.pushMatrix();
      matrices.translate(x, y);
      matrices.scale(scale, scale);
      context.fill(0, 0, Math.round(panelWidth), Math.round(panelHeight), 0x66000000);

      for (int row = 0; row < entries.size(); row++) {
         ItemCountEntry entry = entries.get(row);
         int rowY = PADDING + row * ROW_HEIGHT;
         int textY = rowY + 5;
         context.renderItem(entry.stack(), PADDING, rowY + 2);
         context.drawString(client.font, entry.name(), NAME_X, textY, -1, false);
         int countX = Math.round(panelWidth) - PADDING - entry.countWidth();
         context.drawString(client.font, entry.countText(), countX, textY, -8064, false);
      }

      matrices.popMatrix();
   }

   private boolean isFullyConfigured() {
      // Hud requests dimensions before this class's option fields are initialized.
      return diamond != null
         && emerald != null
         && ironIngot != null
         && goldIngot != null
         && mushroomStew != null
         && scaffoldBlocks != null
         && godItems != null
         && hideZeroCount != null;
   }

   private List<ItemCountEntry> buildEntryList(boolean preview) {
      List<ItemCountEntry> entries = new ArrayList<>();
      boolean demo = preview || client.player == null;
      Tally tally = new Tally();
      if (!demo) {
         var inventory = client.player.getInventory();
         for (int slot = 0; slot < INVENTORY_SLOTS; slot++) tally.add(inventory.getItem(slot));
         tally.add(client.player.getOffhandItem());
      }
      if (diamond.getValue()) addItem(entries, Items.DIAMOND, "Diamond", tally, demo, preview);
      if (emerald.getValue()) addItem(entries, Items.EMERALD, "Emerald", tally, demo, preview);
      if (ironIngot.getValue()) addItem(entries, Items.IRON_INGOT, "Iron", tally, demo, preview);
      if (goldIngot.getValue()) addItem(entries, Items.GOLD_INGOT, "Gold", tally, demo, preview);
      if (mushroomStew.getValue()) addItem(entries, Items.MUSHROOM_STEW, "Stew", tally, demo, preview);
      if (scaffoldBlocks.getValue()) {
         ItemStack icon = tally.blockIcon.isEmpty() ? new ItemStack(Items.STONE) : tally.blockIcon;
         addEntry(entries, icon, "Blocks", demo ? 128 : tally.blocks, preview);
      }
      if (godItems.getValue()) {
         addEntry(entries, new ItemStack(Items.GOLDEN_AXE), "God Axe", demo ? 1 : tally.axes, preview);
         addItem(entries, Items.MACE, "Mace", tally, demo, preview);
         addItem(entries, Items.ENCHANTED_GOLDEN_APPLE, "E-GApple", tally, demo, preview);
         addItem(entries, Items.END_CRYSTAL, "Crystal", tally, demo, preview);
      }
      return entries;
   }

   private final class Tally {
      final Map<Item, Integer> counts = new IdentityHashMap<>();
      final boolean trackBlocks = scaffoldBlocks.getValue(), trackAxes = godItems.getValue();
      int blocks, axes, iconPriority;
      ItemStack blockIcon = ItemStack.EMPTY;

      void add(ItemStack stack) {
         if (stack.isEmpty()) return;
         counts.merge(stack.getItem(), stack.getCount(), Integer::sum);
         if (trackAxes && isGodAxe(stack)) axes += stack.getCount();
         if (trackBlocks && isTrackedItem(stack)) {
            blocks += stack.getCount();
            int priority = stack == client.player.getMainHandItem() ? 3 : stack == client.player.getOffhandItem() ? 2 : 1;
            if (priority > iconPriority) {
               blockIcon = stack;
               iconPriority = priority;
            }
         }
      }
   }

   private void addItem(List<ItemCountEntry> entries, Item item, String name, Tally tally, boolean demo, boolean preview) {
      addEntry(entries, new ItemStack(item), name, demo ? 64 : tally.counts.getOrDefault(item, 0), preview);
   }

   private void addEntry(List<ItemCountEntry> entries, ItemStack stack, String name, int count, boolean preview) {
      if (preview || !hideZeroCount.getValue() || count > 0) {
         String text = Integer.toString(count);
         entries.add(new ItemCountEntry(stack, name, text, client.font.width(text)));
      }
   }

   private boolean isTrackedItem(ItemStack stack) {
      return stack != null
         && !stack.isEmpty()
         && stack.getItem() instanceof BlockItem block
         && !Scaffold.invalidBlocks.contains(block.getBlock())
         && SlotUtils.isGoodForBridging(stack.getItem());
   }

   private boolean isGodAxe(ItemStack stack) {
      return stack != null
         && !stack.isEmpty()
         && stack.getItem().equals(Items.GOLDEN_AXE)
         && stack.getComponents() != null
         && stack.getComponents().toString().contains("一刀999!");
   }

   @Override
   protected Panel buildLayout(boolean preview) {
      List<ItemCountEntry> entries = buildEntryList(preview);
      int nameWidth = 0, countWidth = 0;
      for (ItemCountEntry entry : entries) {
         nameWidth = Math.max(nameWidth, client.font.width(entry.name()));
         countWidth = Math.max(countWidth, entry.countWidth());
      }
      return entries.isEmpty() ? new Panel(entries, 0, 0)
         : new Panel(entries, NAME_X + nameWidth + COUNT_GAP + countWidth + PADDING, PADDING * 2 + ROW_HEIGHT * entries.size());
   }

   record Panel(List<ItemCountEntry> entries, int width, int height) {}
   private record ItemCountEntry(ItemStack stack, String name, String countText, int countWidth) {}
}
