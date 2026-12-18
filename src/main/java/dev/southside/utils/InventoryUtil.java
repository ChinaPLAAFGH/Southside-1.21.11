package dev.southside.utils;

import dev.southside.utils.inventory.InventorySlot;
import dev.southside.utils.player.SlotUtils;
import java.util.function.Predicate;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.enchantment.Enchantments;

public class InventoryUtil {
   private static final SlotClickExecutor SLOT_CLICK_EXECUTOR = new SlotClickExecutor();

   public static boolean isFullBlock(ItemStack stack) {
      return stack.getItem() instanceof BlockItem;
   }

   public static void swap(int slot, int hotbarSlot) {
      MinecraftInstance.client.gameMode.handleInventoryMouseClick(
         MinecraftInstance.client.player.containerMenu.containerId, slot, hotbarSlot,
         ClickType.SWAP, MinecraftInstance.client.player
      );
   }

   public static boolean isGodSlimeBall(ItemStack stack) {
      return stack.getItem() == Items.SLIME_BALL && EnchantmentUtil.getLevel(Enchantments.KNOCKBACK, stack) == 3;
   }

   public static double getBowScore(ItemStack stack) {
      return stack.getItem() instanceof BowItem && stack.isEnchanted() ? EnchantmentUtil.getLevel(Enchantments.POWER, stack) : 0.0;
   }

   public static double getCrossbowScore(ItemStack stack) {
      return stack.getItem() instanceof CrossbowItem && stack.isEnchanted() ? EnchantmentUtil.getLevel(Enchantments.POWER, stack) : 0.0;
   }

   public static boolean isInventoryFull(Inventory inventory) {
      for (ItemStack stack : inventory.getNonEquipmentItems()) {
         if (stack.isEmpty()) {
            return false;
         }
      }
      return true;
   }

   public static boolean isBestWeapon(AbstractContainerMenu screenHandler, ItemStack candidate, boolean comparePlayerInventory) {
      // The recovered source compares the last scanned score, which can replace the candidate score.
      double lastWeaponScore = getWeaponScore(candidate);
      double bestScreenScore = 0.0;
      ItemStack bestScreenWeapon = ItemStack.EMPTY;

      for (int slot = 9; slot < 45; slot++) {
         ItemStack stack = screenHandler.getSlot(slot).getItem();
         if (isWeapon(stack)) {
            lastWeaponScore = getWeaponScore(stack);
            if (lastWeaponScore > bestScreenScore) {
               bestScreenScore = lastWeaponScore;
               bestScreenWeapon = stack;
            }
         }
      }

      if (comparePlayerInventory && MinecraftInstance.client.player != null) {
         double bestInventoryScore = 0.0;
         for (int slot = 0; slot < 36; slot++) {
            ItemStack stack = MinecraftInstance.client.player.getInventory().getItem(slot);
            if (isWeapon(stack)) {
               lastWeaponScore = getWeaponScore(stack);
               if (lastWeaponScore > bestInventoryScore) {
                  bestInventoryScore = lastWeaponScore;
               }
            }
         }
         return lastWeaponScore > bestInventoryScore;
      }
      return bestScreenWeapon.equals(candidate) || lastWeaponScore > bestScreenScore;
   }

   private static boolean isWeapon(ItemStack stack) {
      return !stack.isEmpty() && (dev.southside.utils.ItemKinds.isSword(stack.getItem()) || stack.getItem() instanceof TridentItem);
   }

   private static double getWeaponScore(ItemStack stack) {
      double baseDamage = MinecraftInstance.client.player.getAttributes().hasAttribute(Attributes.ATTACK_DAMAGE)
         ? MinecraftInstance.client.player.getAttributeBaseValue(Attributes.ATTACK_DAMAGE) : 0.0;
      ItemAttributeModifiers modifiers = stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
      double score = modifiers.compute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE, baseDamage, EquipmentSlot.MAINHAND);
      int sharpness = EnchantmentUtil.getLevel(Enchantments.SHARPNESS, stack);
      if (sharpness > 0) {
         score += 1.0 + (sharpness - 1) * 0.5;
      }
      return score;
   }

   public static InventorySlot findSlotAndCount(Predicate<ItemStack> predicate, int lastSlotInclusive) {
      if (MinecraftInstance.client.player == null) {
         return new InventorySlot(0, 0);
      }

      int firstSlot = -1;
      int count = 0;
      for (int slot = 0; slot <= lastSlotInclusive; slot++) {
         ItemStack stack = MinecraftInstance.client.player.getInventory().getItem(slot);
         if (predicate.test(stack)) {
            if (firstSlot == -1) {
               firstSlot = slot;
            }
            count += stack.getCount();
         }
      }
      return new InventorySlot(firstSlot, count);
   }

   public static boolean isItemIn(Item[] items, ItemStack stack) {
      for (Item item : items) {
         if (stack.getItem() == item) {
            return true;
         }
      }
      return false;
   }

   public static InventorySlot findSlotAndCountByPredicate(Predicate<ItemStack> predicate) {
      return MinecraftInstance.client.player == null
         ? new InventorySlot(0, 0)
         : findSlotAndCount(predicate, MinecraftInstance.client.player.getInventory().getContainerSize());
   }

   public static InventorySlot findInventorySlot(Item... items) {
      return findSlotAndCountByPredicate(stack -> isItemIn(items, stack));
   }

   public static SlotClickExecutor pickup() {
      SLOT_CLICK_EXECUTOR.slotActionType = ClickType.PICKUP;
      return SLOT_CLICK_EXECUTOR;
   }

   public record ScoredItemSlot(int slotIndex, double score, ItemStack itemStack) {
   }

   public static class SlotClickExecutor {
      public ClickType slotActionType;
      public boolean clickBothSlots;
      public int primarySlot = -1;
      public int secondarySlot = -1;
      public int button;
      public boolean clickInProgress;

      private SlotClickExecutor() {
      }

      public SlotClickExecutor withPrimarySlot(int screenSlot) {
         this.primarySlot = screenSlot;
         return this;
      }

      public SlotClickExecutor withResolvedSlot(int inventorySlot) {
         return this.withPrimarySlot(SlotUtils.toScreenSlot(inventorySlot));
      }

      public void clickSlotAsSecondary(int screenSlot) {
         this.secondarySlot = screenSlot;
         this.execute();
      }

      public void resolveThenClickSecondary(int inventorySlot) {
         this.clickSlotAsSecondary(SlotUtils.toScreenSlot(inventorySlot));
      }

      public void clickSlotBoth(int screenSlot) {
         this.primarySlot = this.secondarySlot = screenSlot;
         this.execute();
      }

      public void resolveAndClickBothSlots(int inventorySlot) {
         this.clickSlotBoth(SlotUtils.toScreenSlot(inventorySlot));
      }

      public void clickSlot(int screenSlot) {
         MinecraftInstance.client.gameMode.handleInventoryMouseClick(
            MinecraftInstance.client.player.containerMenu.containerId, screenSlot, this.button, this.slotActionType, MinecraftInstance.client.player
         );
      }

      public void execute() {
         boolean cursorWasEmpty = MinecraftInstance.client.player.containerMenu.getCarried().isEmpty();
         if (this.slotActionType == ClickType.SWAP) {
            this.button = this.primarySlot;
            this.primarySlot = this.secondarySlot;
         }

         if (this.slotActionType != null && this.primarySlot != -1 && this.secondarySlot != -1) {
            this.clickSlot(this.primarySlot);
            if (this.clickBothSlots) {
               this.clickSlot(this.secondarySlot);
            }
         }

         ClickType completedAction = this.slotActionType;
         boolean clickedBothSlots = this.clickBothSlots;
         int completedPrimarySlot = this.primarySlot;
         int completedSecondarySlot = this.secondarySlot;
         this.slotActionType = null;
         this.clickBothSlots = false;
         this.primarySlot = -1;
         this.secondarySlot = -1;
         this.button = 0;

         if (!this.clickInProgress
            && cursorWasEmpty
            && completedAction == ClickType.PICKUP
            && clickedBothSlots
            && completedPrimarySlot != -1
            && completedSecondarySlot != -1
            && !MinecraftInstance.client.player.containerMenu.getCarried().isEmpty()) {
            this.clickInProgress = true;
            InventoryUtil.pickup().clickSlotBoth(completedPrimarySlot);
            this.clickInProgress = false;
         }
      }
   }
}
