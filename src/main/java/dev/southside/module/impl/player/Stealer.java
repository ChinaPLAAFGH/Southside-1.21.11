package dev.southside.module.impl.player;

import cc.polyfrost.oneconfig.config.options.impl.Slider;
import cc.polyfrost.oneconfig.config.options.impl.Switch;
import dev.southside.Southside;
import dev.southside.event.Stage;
import dev.southside.event.events.MotionEvent;
import dev.southside.event.events.RotationEvent;
import dev.southside.manager.GameplayState;
import dev.southside.module.impl.combat.KillAura;
import dev.southside.module.impl.world.ChestAura;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.module.impl.world.Scaffold;
import dev.southside.orbit.EventHandler;
import dev.southside.utils.InventoryUtil;
import dev.southside.utils.EnchantmentUtil;
import dev.southside.utils.ItemUtil;
import dev.southside.utils.TimerUtil;
import dev.southside.utils.player.InventoryItemSearch;
import dev.southside.utils.player.StealerItemUtil;
import dev.southside.utils.raytrace.ClientRayTraceUtil;
import dev.southside.utils.rotation.RotationUtils;
import dev.southside.utils.types.Rotation;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Stream;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ExperienceBottleItem;
import net.minecraft.world.item.FireworkRocketItem;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.PlayerHeadItem;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.WritableBookItem;
import net.minecraft.world.item.WrittenBookItem;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.EnderChestBlock;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public class Stealer extends Module {
   private static final TimerUtil saveIntervalTimer = new TimerUtil();
   private static final TimerUtil multiStackTimer = new TimerUtil();
   private static final TimerUtil closeDelayTimer = new TimerUtil();
   private static final long RECENT_CLICK_WINDOW_MILLIS = 150L;

   public final Switch useSwap = new Switch("Use Swap", false);
   public final Switch silentlyStealing = new Switch("Silently Stealing", false);
   public final Switch instant = new Switch("Instant", false);
   public final Switch smart = new Switch("Smart", false);
   public final Switch doubleClick = new Switch("DoubleClick", false);
   public final Switch doubleClickHalf = new Switch("DoubleClickHalf", false);
   public final Switch invManage = new Switch("InvManage", false);
   public final Switch invManagerBoost = new Switch("InvManager Boost", false);
   public final Slider startDelay = new Slider("Start Delay", 350, 0, 600, 1);
   public final Slider closeDelay = new Slider("Close Delay", 350, 0, 600, 1);
   public final Slider minDelay = new Slider("Min Delay", 80, 0, 200, 1);
   public final Slider maxDelay = new Slider("Max Delay", 100, 0, 200, 1);
   public final Slider multiStackDelay = new Slider("Multi Stack Delay", 130, 0, 200, 1);
   public final Switch enderChest = new Switch("Ender Chest", false);
   public final Switch autoDisable = new Switch("Auto Disable", false);
   private long nextClickDelay;
   private Screen previousScreen;

   public Stealer() {
      super(Category.Player, "Stealer", "打不过zen");
   }

   @Override
   public void initPostRunnable() {
      linkMinMax(minDelay, maxDelay);
   }

   @EventHandler(priority = 1)
   public void onMotion(MotionEvent event) {
      if (event.getPhase() == Stage.POST || mc.player == null || mc.level == null) {
         return;
      }
      if (!GameplayState.canAct()) {
         this.resetLooting();
         if (autoDisable.getValue()) setEnabled(false);
         return;
      }
      if (autoDisable.getValue() && mc.player.tickCount <= 1) {
         setEnabled(false);
         return;
      }
      if (this.interruptForCombat()) {
         return;
      }

      Screen currentScreen = mc.screen;
      if (currentScreen instanceof ContainerScreen container) {
         ChestMenu handler = container.getMenu();
         if (currentScreen != previousScreen) {
            saveIntervalTimer.reset();
            nextClickDelay = (long)startDelay.getValue().floatValue();
         } else if (isSupportedContainer(container)) {
            if (!instant.getValue() && isContainerFinished(handler) && saveIntervalTimer.hasElapsed(nextClickDelay)) {
               closeWhenReady();
            } else if (instant.getValue() && saveIntervalTimer.hasElapsed(nextClickDelay)) {
               if (!stealInstantly(handler)) {
                  return;
               }
            } else {
               stealWithDelay(handler);
            }
         }
      }
      previousScreen = currentScreen;
   }

   @Override
   public void onDisable() {
      this.resetLooting();
   }

   public void resetLooting() {
      this.previousScreen = null;
      this.nextClickDelay = 0L;
      saveIntervalTimer.reset();
      closeDelayTimer.reset();
   }

   @EventHandler(priority = -150)
   public void onRotation(RotationEvent event) {
      this.interruptForCombat();
   }

   public boolean interruptForCombat() {
      if (!GameplayState.canAct() || !(mc.screen instanceof ContainerScreen container)
         || !this.isSupportedContainer(container)) {
         return false;
      }
      KillAura aura = Southside.INSTANCE.getModuleManager().getModuleByClass(KillAura.class);
      if (mc.player.hurtTime <= 0 && (aura == null || !aura.hasCombatTarget())) {
         return false;
      }
      ChestAura chestAura = Southside.INSTANCE.getModuleManager().getModuleByClass(ChestAura.class);
      if (chestAura != null) chestAura.pauseForCombat();
      // An interrupted chest is still available to loot after combat.
      Southside.INSTANCE.getChestTracker().openedChests.clear();
      Southside.INSTANCE.getChestTracker().pendingOpenChests.clear();
      mc.player.closeContainer();
      this.resetLooting();
      return true;
   }

   private boolean isSupportedContainer(ContainerScreen container) {
      String title = container.getTitle().getString();
      return title.equals(Component.translatable("container.chest").getString())
         || title.equals(Component.translatable("container.chestDouble").getString())
         || title.equals("Chest")
         || enderChest.getValue() && title.equals(Component.translatable("container.enderchest").getString());
   }

   private boolean stealInstantly(ChestMenu handler) {
      List<SlotOperation> operations = new ArrayList<>();
      buildStealOperations(operations, handler);
      if (operations.isEmpty()) {
         finishInstantSteal();
         return false;
      }

      boolean resetDelay = true;
      // Operations are rebuilt after each click; execute the original batch in its original order.
      for (SlotOperation operation : List.copyOf(operations)) {
         executeOperation(operation);
         if (operation.type == OperationType.QUICK_MOVE && smart.getValue()) {
            resetClickDelay();
            return false;
         }
         buildStealOperations(operations, handler);
         if (operations.isEmpty()) {
            if (finishInstantSteal()) {
               break;
            }
            resetDelay = false;
            break;
         }
      }
      if (resetDelay) {
         resetClickDelay();
      }
      return true;
   }

   private void executeOperation(SlotOperation operation) {
      int syncId = mc.player.containerMenu.containerId;
      switch (operation.type) {
         case MOVE_TO_INVENTORY -> {
            click(syncId, operation.sourceSlot, 40, ClickType.SWAP);
            if (!mc.player.getOffhandItem().isEmpty()) {
               click(syncId, operation.targetSlot, 40, ClickType.SWAP);
               if (doubleClick.getValue() && operation.stack != null && isPartialStack(operation.stack)) {
                  click(syncId, operation.targetSlot, 0, ClickType.PICKUP);
                  click(syncId, operation.targetSlot, 0, ClickType.PICKUP_ALL);
                  if (doubleClickHalf.getValue()) {
                     click(syncId, operation.targetSlot, 0, ClickType.PICKUP);
                  }
               }
            }
         }
         case MOVE_TO_OFFHAND -> click(syncId, operation.sourceSlot, 40, ClickType.SWAP);
         case QUICK_MOVE -> click(syncId, operation.sourceSlot, 0, ClickType.QUICK_MOVE);
         case SWAP_TO_HOTBAR -> swapAndQuickMove(syncId, operation.sourceSlot, operation.targetSlot);
      }
   }

   private void stealWithDelay(ChestMenu handler) {
      for (int slot : shuffledContainerSlots(handler)) {
         ItemStack stack = handler.getSlot(slot).getItem();
         if (!shouldConsiderItem(stack) || !shouldStealItem(handler, stack) || !saveIntervalTimer.hasElapsed(nextClickDelay)) {
            continue;
         }
         OptionalInt hotbarSlot = invManagerBoost.getValue() ? findBoostSlot(stack) : OptionalInt.empty();
         if (hotbarSlot.isPresent() && swapAndQuickMove(handler.containerId, slot, hotbarSlot.getAsInt())) {
            resetClickDelay();
            break;
         }

         boolean delayNextClick = !instant.getValue();
         if (useSwap.getValue()) {
            int bufferSlot = findSwapBufferSlot();
            if (bufferSlot == -1 || bufferSlot + 18 >= 54) {
               mc.player.closeContainer();
            } else if (stack.getMaxStackSize() <= 1) {
               if (bufferSlot < 9) {
                  click(handler.containerId, slot, bufferSlot, ClickType.SWAP);
               } else {
                  click(handler.containerId, bufferSlot + 18, 8, ClickType.SWAP);
                  click(handler.containerId, slot, 8, ClickType.SWAP);
               }
            } else if (multiStackTimer.hasElapsed(multiStackDelay.getValue().longValue())) {
               click(handler.containerId, slot, 0, ClickType.QUICK_MOVE);
               multiStackTimer.reset();
            }
         } else {
            click(handler.containerId, slot, 0, ClickType.QUICK_MOVE);
         }
         if (delayNextClick) {
            resetClickDelay();
            break;
         }
      }
   }

   private void closeWhenReady() {
      if (closeDelayTimer.hasElapsed(closeDelay.getValue().intValue())) {
         Southside.INSTANCE.getChestTracker().flushOpenedChests();
         mc.player.closeContainer();
         closeDelayTimer.reset();
      }
   }

   private boolean finishInstantSteal() {
      if (saveIntervalTimer.hasElapsed(nextClickDelay)) {
         if (instant.getValue() && InventoryUtil.isInventoryFull(mc.player.getInventory())) {
            mc.player.closeContainer();
            sendChatCaution("The inventory is full while instant stealing.");
            sendChatCaution("Please clean your inventory and reopen the chest");
            return true;
         }
         closeWhenReady();
      }
      return false;
   }

   private void resetClickDelay() {
      saveIntervalTimer.reset();
      long lower = Math.max(0L, Math.min(minDelay.getValue().longValue(), maxDelay.getValue().longValue()));
      long upper = Math.max(0L, Math.max(minDelay.getValue().longValue(), maxDelay.getValue().longValue()));
      nextClickDelay = ThreadLocalRandom.current().nextLong(lower, upper + 1L);
   }

   public static boolean hasClickedRecently() {
      return !saveIntervalTimer.hasElapsed(RECENT_CLICK_WINDOW_MILLIS);
   }

   private static void click(int syncId, int slot, int button, ClickType action) {
      mc.gameMode.handleInventoryMouseClick(syncId, slot, button, action, mc.player);
   }

   private static List<Integer> shuffledContainerSlots(ChestMenu handler) {
      List<Integer> slots = new ArrayList<>();
      for (int slot = 0; slot < handler.getRowCount() * 9; slot++) {
         slots.add(slot);
      }
      Collections.shuffle(slots);
      return slots;
   }

   private void buildStealOperations(List<SlotOperation> operations, ChestMenu handler) {
      operations.clear();
      List<Integer> slots = shuffledContainerSlots(handler);
      boolean useFallback = true;
      if (invManage.getValue()) {
         useFallback = !addInventorySortingOperations(operations);
         List<SlotOperation> offhandOperations = new ArrayList<>();
         if (!useFallback) {
            addOffhandOperation(offhandOperations);
         }
         for (int slot : slots) {
            if (hasSource(operations, slot) || hasSource(offhandOperations, slot)) {
               continue;
            }
            ItemStack stack = handler.getSlot(slot).getItem();
            if (shouldConsiderItem(stack) && shouldStealItem(handler, stack)
               && (!invManagerBoost.getValue() || !addBoostOperation(operations, slot, stack))) {
               addAvailableQuickMove(operations, offhandOperations, slot, stack, 0);
            }
         }
         if (!useFallback) {
            addOffhandOperation(operations);
         }
      }
      if (useFallback) {
         for (int slot : slots) {
            ItemStack stack = handler.getSlot(slot).getItem();
            if (shouldConsiderItem(stack) && shouldStealItem(handler, stack)
               && (!invManagerBoost.getValue() || !addBoostOperation(operations, slot, stack))) {
               addAvailableQuickMove(operations, List.of(), slot, stack, isPartialStack(stack) && smart.getValue() ? -1 : 0);
            }
         }
      }
   }

   private static boolean hasSource(List<SlotOperation> operations, int slot) {
      return operations.stream().anyMatch(operation -> operation.sourceSlot == slot);
   }

   private static boolean hasTarget(List<SlotOperation> operations, int slot) {
      return operations.stream().anyMatch(operation -> operation.targetSlot == slot);
   }

   private static void addAvailableQuickMove(List<SlotOperation> operations, List<SlotOperation> reserved,
                                             int sourceSlot, ItemStack stack, int targetSlot) {
      for (Slot slot : mc.player.containerMenu.slots) {
         if (slot.container == mc.player.getInventory() && slot.getItem().isEmpty()
            && !hasTarget(operations, slot.index) && !hasTarget(reserved, slot.index)) {
            operations.add(new SlotOperation(sourceSlot, targetSlot, OperationType.QUICK_MOVE, stack));
            break;
         }
      }
   }

   private boolean addInventorySortingOperations(List<SlotOperation> operations) {
      if (!invManage.getValue() || !instant.getValue()) {
         return false;
      }
      if (!(mc.screen instanceof ContainerScreen)) {
         return true;
      }
      InvManager manager = inventoryManager();
      if (!manager.areHotbarSlotsUnique()) {
         sendChatInfo("Inv 配置错误..");
         return false;
      }
      if (manager.switchGoldenApple.getValue() && !manager.offhandItems.isMode("Golden Apple")) {
         addItemSwap(operations, inventorySlot(manager.goldenAppleSlot), Items.GOLDEN_APPLE);
      }
      if (manager.switchBlock.getValue()) {
         int slot = inventorySlot(manager.blockSlot);
         ItemStack current = mc.player.getInventory().getNonEquipmentItems().get(slot);
         ItemStack best = StealerItemUtil.findBestBlockStack();
         if (best != null && (best.getCount() > current.getCount() || isRejectedBlock(current))
            && !manager.offhandItems.isMode("Block")) {
            addStackSwap(operations, slot, best);
         }
      }
      if (manager.switchSword.getValue()) {
         int slot = inventorySlot(manager.swordSlot);
         ItemStack best = StealerItemUtil.findBestSwordStack();
         ItemStack axe = StealerItemUtil.findBestSharpnessAxeStack();
         if (StealerItemUtil.getAxeScore(axe) > StealerItemUtil.getSwordScore(best)) {
            best = axe;
         }
         ItemStack current = mc.player.getInventory().getNonEquipmentItems().get(slot);
         if (best != null && weaponScore(best) > weaponScore(current)) {
            addStackSwap(operations, slot, best);
         }
      }
      if (manager.switchPickaxe.getValue()) {
         addMiningToolSwap(operations, inventorySlot(manager.pickaxeSlot), StealerItemUtil.findBestPickaxeStack(), dev.southside.utils.ItemKinds::isPickaxe);
      }
      if (manager.switchAxe.getValue()) {
         addMiningToolSwap(operations, inventorySlot(manager.axeSlot), StealerItemUtil.findBestAxeStack(), item -> item instanceof AxeItem);
      }
      if (manager.switchRod.getValue() && !manager.offhandItems.isMode("Fishing Rod")) {
         int slot = inventorySlot(manager.rodSlot);
         if (!(mc.player.getInventory().getNonEquipmentItems().get(slot).getItem() instanceof FishingRodItem)) {
            addStackSwap(operations, slot, StealerItemUtil.findFishingRodStack());
         }
      }
      if (manager.switchEnderPearl.getValue()) {
         addItemSwap(operations, inventorySlot(manager.enderPearlSlot), Items.ENDER_PEARL);
      }
      if (manager.switchWaterBucket.getValue()) {
         addItemSwap(operations, inventorySlot(manager.waterBucketSlot), Items.WATER_BUCKET);
      }
      if (manager.switchFireball.getValue()) {
         addItemSwap(operations, inventorySlot(manager.fireballSlot), Items.FIRE_CHARGE);
      }
      if (InvManager.isKeepEggsSnowballsEnabled() && manager.switchEggsSnowballs.getValue() && !manager.offhandItems.isMode("Projectile")) {
         int slot = inventorySlot(manager.eggsSnowballsSlot);
         if (containerItemCount(Items.EGG) > 0) {
            addItemSwap(operations, slot, Items.EGG);
         } else if (containerItemCount(Items.SNOWBALL) > 0) {
            addItemSwap(operations, slot, Items.SNOWBALL);
         }
      }
      return true;
   }

   private void addMiningToolSwap(List<SlotOperation> operations, int slot, ItemStack best, java.util.function.Predicate<Item> toolType) {
      ItemStack current = mc.player.getInventory().getNonEquipmentItems().get(slot);
      if (best != null && toolType.test(best.getItem())
         && (ItemUtil.getToolMiningSpeed(best) > ItemUtil.getToolMiningSpeed(current) || !toolType.test(current.getItem()))) {
         addStackSwap(operations, slot, best);
      }
   }

   private void addStackSwap(List<SlotOperation> operations, int inventorySlot, ItemStack stack) {
      ItemStack current = mc.player.getInventory().getNonEquipmentItems().get(inventorySlot);
      if (canMoveInventoryStack(current) && stack != current) {
         int sourceSlot = findContainerStack(stack);
         if (sourceSlot != -1) {
            operations.add(new SlotOperation(sourceSlot, toScreenSlot(inventorySlot), OperationType.MOVE_TO_INVENTORY, stack));
         }
      }
   }

   private void addItemSwap(List<SlotOperation> operations, int inventorySlot, Item item) {
      ItemStack current = mc.player.getInventory().getNonEquipmentItems().get(inventorySlot);
      if (!canMoveInventoryStack(current)) {
         return;
      }
      int sourceSlot = findContainerItem(item);
      if (sourceSlot != -1) {
         ItemStack candidate = mc.player.containerMenu.getSlot(sourceSlot).getItem();
         if (current.getItem() != item || current.getCount() < candidate.getCount()) {
            operations.add(new SlotOperation(sourceSlot, toScreenSlot(inventorySlot), OperationType.MOVE_TO_INVENTORY, candidate));
         }
      }
   }

   private void addOffhandOperation(List<SlotOperation> operations) {
      if (!invManage.getValue() || !instant.getValue() || !(mc.screen instanceof ContainerScreen container)) {
         return;
      }
      InvManager manager = inventoryManager();
      ItemStack offhand = mc.player.getOffhandItem();
      int sourceSlot = -1;
      if (manager.offhandItems.isMode("Golden Apple")) {
         sourceSlot = findContainerOrInventoryItem(Items.GOLDEN_APPLE);
         if (sourceSlot != -1 && offhand != null && offhand.getCount() >= container.getMenu().getSlot(sourceSlot).getItem().getCount()) {
            return;
         }
      } else if (manager.offhandItems.isMode("Projectile")) {
         ItemStack best = StealerItemUtil.getAllSlots().stream()
            .filter(StealerItemUtil::isThrowableProjectile)
            .sorted(Comparator.comparingDouble(StealerItemUtil::getNegatedStackCount))
            .filter(StealerItemUtil::isInOtherInventory)
            .map(Slot::getItem).findFirst().orElse(null);
         if (best != null) {
            sourceSlot = findContainerStack(best);
         } else {
            best = inventoryStacks().filter(ItemUtil::isUsableThrowable).max(Comparator.comparingInt(ItemStack::getCount)).orElse(null);
            sourceSlot = toScreenSlot(findInventoryStack(best));
         }
         if (sourceSlot != -1 && offhand != null && isProjectile(offhand)
            && offhand.getCount() >= container.getMenu().getSlot(sourceSlot).getItem().getCount()) {
            return;
         }
      } else if (manager.offhandItems.isMode("Fishing Rod")) {
         sourceSlot = findContainerOrInventoryItem(Items.FISHING_ROD);
      } else if (manager.offhandItems.isMode("Block")) {
         ItemStack best = StealerItemUtil.findBestBlockStack();
         if (best != null) {
            sourceSlot = findContainerStack(best);
         } else {
            best = inventoryStacks().filter(ItemUtil::isValidPlacementBlock).max(Comparator.comparingInt(ItemStack::getCount)).orElse(null);
            sourceSlot = toScreenSlot(findInventoryStack(best));
         }
      }
      if (sourceSlot != -1) {
         operations.add(new SlotOperation(sourceSlot, -1, OperationType.MOVE_TO_OFFHAND, null));
      }
   }

   private boolean addBoostOperation(List<SlotOperation> operations, int slot, ItemStack stack) {
      OptionalInt target = findBoostSlot(stack);
      if (target.isEmpty()) {
         return false;
      }
      operations.add(new SlotOperation(slot, target.getAsInt(), OperationType.SWAP_TO_HOTBAR, stack));
      return true;
   }

   private OptionalInt findBoostSlot(ItemStack stack) {
      InvManager manager = inventoryManager();
      if (!invManagerBoost.getValue() || stack == null || stack.isEmpty() || mc.player == null || !manager.areHotbarSlotsUnique()) {
         return OptionalInt.empty();
      }
      int slot = boostSlot(manager.switchGoldenApple.getValue() && !manager.offhandItems.isMode("Golden Apple") && stack.is(Items.GOLDEN_APPLE),
         manager.goldenAppleSlot, current -> hasMore(stack, current));
      if (slot != -1) return OptionalInt.of(slot);

      slot = boostSlot(manager.switchBlock.getValue() && !manager.offhandItems.isMode("Block") && isBoostBlock(stack),
         manager.blockSlot, current -> !isBoostBlock(current) || stack.getCount() > current.getCount());
      if (slot != -1) return OptionalInt.of(slot);

      slot = boostSlot(manager.switchSword.getValue() && (dev.southside.utils.ItemKinds.isSword(stack.getItem()) || ItemUtil.isSharpness8To49Axe(stack)),
         manager.swordSlot, current -> meleeScore(stack) > meleeScore(current));
      if (slot != -1) return OptionalInt.of(slot);

      slot = boostSlot(manager.switchPickaxe.getValue() && dev.southside.utils.ItemKinds.isPickaxe(stack.getItem()), manager.pickaxeSlot,
         current -> ItemUtil.getToolMiningSpeed(stack) > (dev.southside.utils.ItemKinds.isPickaxe(current.getItem()) ? ItemUtil.getToolMiningSpeed(current) : 0.0F));
      if (slot != -1) return OptionalInt.of(slot);

      slot = boostSlot(manager.switchAxe.getValue() && stack.getItem() instanceof AxeItem && !ItemUtil.isSharpness8To49Axe(stack), manager.axeSlot,
         current -> ItemUtil.getToolMiningSpeed(stack) > (current.getItem() instanceof AxeItem ? ItemUtil.getToolMiningSpeed(current) : 0.0F));
      if (slot != -1) return OptionalInt.of(slot);

      slot = boostSlot(manager.switchRod.getValue() && !manager.offhandItems.isMode("Fishing Rod") && stack.getItem() instanceof FishingRodItem,
         manager.rodSlot, current -> !(current.getItem() instanceof FishingRodItem));
      if (slot != -1) return OptionalInt.of(slot);

      slot = boostSlot(manager.switchBowOrCrossbow.getValue() && (stack.getItem() instanceof BowItem || stack.getItem() instanceof CrossbowItem),
         manager.bowSlot, current -> bowScore(manager, stack) > 0.0F && bowScore(manager, stack) > bowScore(manager, current));
      if (slot != -1) return OptionalInt.of(slot);

      slot = boostSlot(manager.switchEnderPearl.getValue() && stack.is(Items.ENDER_PEARL), manager.enderPearlSlot, current -> hasMore(stack, current));
      if (slot != -1) return OptionalInt.of(slot);
      slot = boostSlot(manager.switchWaterBucket.getValue() && stack.is(Items.WATER_BUCKET), manager.waterBucketSlot, current -> hasMore(stack, current));
      if (slot != -1) return OptionalInt.of(slot);
      slot = boostSlot(manager.switchFireball.getValue() && stack.is(Items.FIRE_CHARGE), manager.fireballSlot, current -> hasMore(stack, current));
      if (slot != -1) return OptionalInt.of(slot);
      slot = boostSlot(InvManager.isKeepEggsSnowballsEnabled() && manager.switchEggsSnowballs.getValue()
         && !manager.offhandItems.isMode("Projectile") && isProjectile(stack), manager.eggsSnowballsSlot,
         current -> current.isEmpty() || !isProjectile(current) || stack.getCount() > current.getCount());
      return slot == -1 ? OptionalInt.empty() : OptionalInt.of(slot);
   }

   private static int boostSlot(boolean enabled, Slider setting, Predicate<ItemStack> shouldReplace) {
      if (!enabled || setting == null) {
         return -1;
      }
      int slot = Math.max(1, Math.min(9, Math.round(setting.getValue().floatValue()))) - 1;
      return shouldReplace.test(mc.player.getInventory().getNonEquipmentItems().get(slot)) ? slot : -1;
   }

   private boolean isContainerFinished(ChestMenu handler) {
      for (int slot = 0; slot < handler.getRowCount() * 9; slot++) {
         ItemStack stack = handler.getSlot(slot).getItem();
         if (!stack.isEmpty() && shouldConsiderItem(stack) && shouldStealItem(handler, stack)) {
            return false;
         }
      }
      return true;
   }

   private boolean shouldStealItem(ChestMenu handler, ItemStack stack) {
      if (StealerItemUtil.isValuableSpecialItem(stack) || ItemUtil.isSharpness8To49Axe(stack)) {
         return true;
      }
      for (int slot = 0; slot < handler.getRowCount() * 9; slot++) {
         ItemStack other = handler.getSlot(slot).getItem();
         if (dev.southside.utils.ItemKinds.isArmor(stack.getItem()) && dev.southside.utils.ItemKinds.isArmor(other.getItem())) {
            EquipmentSlot equipmentSlot = Objects.requireNonNull(stack.get(DataComponents.EQUIPPABLE)).slot();
            float score = ItemUtil.getArmorScore(stack);
            if (StealerItemUtil.getArmorScoreByEquipmentSlot(equipmentSlot) >= score) {
               return false;
            }
            return !(score < bestInventoryScore(candidate -> ItemUtil.isArmorForSlot(equipmentSlot, candidate), ItemUtil::getArmorScore));
         }
         if (dev.southside.utils.ItemKinds.isSword(stack.getItem()) && dev.southside.utils.ItemKinds.isSword(other.getItem())) {
            if (ItemUtil.getSwordAttackDamage(other) > ItemUtil.getSwordAttackDamage(stack)) {
               return false;
            }
         } else {
            boolean sameToolType = dev.southside.utils.ItemKinds.isPickaxe(stack.getItem()) && dev.southside.utils.ItemKinds.isPickaxe(other.getItem())
               || stack.getItem() instanceof AxeItem && other.getItem() instanceof AxeItem
               || stack.getItem() instanceof ShovelItem && other.getItem() instanceof ShovelItem;
            if (sameToolType && ItemUtil.getToolMiningSpeed(other) > ItemUtil.getToolMiningSpeed(stack)) {
               return false;
            }
         }
      }
      return true;
   }

   public static boolean shouldConsiderItem(ItemStack stack) {
      Item item = stack.getItem();
      if (stack.isEmpty() || item == Items.BOOK || item == Items.BOOKSHELF || item == Items.WRITABLE_BOOK) {
         return false;
      }
      if (StealerItemUtil.isValuableSpecialItem(stack) || ItemUtil.isSharpness8To49Axe(stack)) {
         return true;
      }
      if (dev.southside.utils.ItemKinds.isArmor(item)) {
         EquipmentSlot slot = Objects.requireNonNull(stack.get(DataComponents.EQUIPPABLE)).slot();
         return !(ItemUtil.getArmorScore(stack) <= bestInventoryScore(candidate -> ItemUtil.isArmorForSlot(slot, candidate), ItemUtil::getArmorScore));
      }
      if (dev.southside.utils.ItemKinds.isSword(item)) {
         return !(ItemUtil.getSwordAttackDamage(stack) <= bestInventoryScore(ItemUtil::isSword, ItemUtil::getSwordAttackDamage));
      }
      if (dev.southside.utils.ItemKinds.isPickaxe(item)) {
         return !(ItemUtil.getToolMiningSpeed(stack) <= bestInventoryScore(ItemUtil::isUsablePickaxe, ItemUtil::getToolMiningSpeed));
      }
      if (item instanceof AxeItem) {
         return !(ItemUtil.getToolMiningSpeed(stack) <= bestInventoryScore(ItemUtil::isUsableAxe, ItemUtil::getToolMiningSpeed));
      }
      if (item instanceof ShovelItem) {
         return !(ItemUtil.getToolMiningSpeed(stack) <= bestInventoryScore(ItemUtil::isUsableShovel, ItemUtil::getToolMiningSpeed));
      }
      if (item instanceof CrossbowItem) {
         return !(ItemUtil.getCrossbowScore(stack) <= bestInventoryScore(ItemUtil::isUsableCrossbow, ItemUtil::getCrossbowScore));
      }
      if (item instanceof BowItem) {
         float punchScore = ItemUtil.getBowPunchScore(stack);
         if (punchScore > 10.0F && canMoveInventoryStack(stack)) {
            return !(punchScore <= bestInventoryScore(ItemUtil::isUsableBow, ItemUtil::getBowPunchScore));
         }
         float powerScore = ItemUtil.getBowPowerScore(stack);
         if (powerScore > 10.0F && canMoveInventoryStack(stack)) {
            return !(powerScore <= bestInventoryScore(ItemUtil::isUsableBow, ItemUtil::getBowPowerScore));
         }
      }
      if (item == Items.COMPASS) {
         return inventoryStacks().noneMatch(candidate -> candidate.getItem() == item);
      }
      if (item == Items.WATER_BUCKET && inventoryItemCount(item) >= InvManager.getMaxWaterBucketCount()) {
         return false;
      }
      if (item == Items.LAVA_BUCKET && inventoryItemCount(item) >= InvManager.getMaxLavaBucketCount()) {
         return false;
      }
      if (item instanceof BlockItem && !isRejectedBlock(stack)
         && inventoryStacks().filter(ItemUtil::isValidScaffoldBlock).mapToInt(ItemStack::getCount).sum() + stack.getCount() >= InvManager.getMaxBlockSize()) {
         return false;
      }
      if (item == Items.ARROW && inventoryItemCount(item) + stack.getCount() >= InvManager.getMaxArrowSize()) {
         return false;
      }
      if (item instanceof FishingRodItem && inventoryItemCount(Items.FISHING_ROD) >= 1) {
         return false;
      }
      if (isProjectile(stack) && (inventoryItemCount(Items.SNOWBALL) + inventoryItemCount(Items.EGG) + stack.getCount() >= InvManager.getMaxEggsSnowballsSize()
         || !InvManager.isKeepEggsSnowballsEnabled())) {
         return false;
      }
      return !(item instanceof WrittenBookItem || item instanceof WritableBookItem
         || item instanceof ExperienceBottleItem || item instanceof FireworkRocketItem
         || item == Items.CHEST || item == Items.ANVIL || item == Items.ENCHANTING_TABLE || item == Items.COBWEB
         || item == Items.WHEAT_SEEDS || item == Items.BEETROOT_SEEDS || item == Items.MELON_SEEDS
         || item == Items.PUMPKIN_SEEDS || item == Items.TORCHFLOWER_SEEDS || item == Items.FLINT_AND_STEEL);
   }

   private static Stream<ItemStack> inventoryStacks() {
      return Stream.concat(mc.player.getInventory().getNonEquipmentItems().stream(), dev.southside.utils.EquipmentInventory.armor(mc.player.getInventory()).stream());
   }

   private static float bestInventoryScore(Predicate<ItemStack> filter, Function<ItemStack, Float> score) {
      return inventoryStacks().filter(filter).map(score).max(Float::compareTo).orElse(0.0F);
   }

   private static int inventoryItemCount(Item item) {
      return inventoryStacks().filter(stack -> stack.getItem() == item).mapToInt(ItemStack::getCount).sum();
   }

   private static int containerItemCount(Item item) {
      return StealerItemUtil.getAllSlots().stream().filter(StealerItemUtil::isInOtherInventory)
         .filter(slot -> slot.getItem().getItem() == item).mapToInt(slot -> slot.getItem().getCount()).sum();
   }

   private static InvManager inventoryManager() {
      return Southside.INSTANCE.getModuleManager().getModuleByClass(InvManager.class);
   }

   private static boolean canMoveInventoryStack(ItemStack stack) {
      if (stack.isEmpty()) {
         return true;
      }
      if (stack.getItem() instanceof PlayerHeadItem) {
         return false;
      }
      String name = stack.getHoverName().getString();
      return !name.contains("Click") && !name.contains("Right") && !name.contains("点击") && !name.contains("Teleport")
         && !name.contains("使用") && !name.contains("传送") && !name.contains("再来");
   }

   private static boolean isRejectedBlock(ItemStack stack) {
      return stack != null && !stack.isEmpty() && stack.getItem() instanceof BlockItem block
         && (!block.getBlock().defaultBlockState().isCollisionShapeFullBlock(mc.level != null ? mc.level : EmptyBlockGetter.INSTANCE, BlockPos.ZERO)
            || Scaffold.invalidBlocks.contains(block.getBlock()));
   }

   private static boolean isBoostBlock(ItemStack stack) {
      return stack.getItem() instanceof BlockItem block && !Scaffold.invalidBlocks.contains(block.getBlock());
   }

   private static boolean isProjectile(ItemStack stack) {
      return stack.is(Items.EGG) || stack.is(Items.SNOWBALL);
   }

   private static boolean isPartialStack(ItemStack stack) {
      return !stack.isEmpty() && stack.getCount() < stack.getMaxStackSize();
   }

   private static boolean hasMore(ItemStack candidate, ItemStack current) {
      return current.isEmpty() || current.getItem() != candidate.getItem() || candidate.getCount() > current.getCount();
   }

   private static float weaponScore(ItemStack stack) {
      return stack != null && dev.southside.utils.ItemKinds.isSword(stack.getItem()) ? StealerItemUtil.getSwordScore(stack) : StealerItemUtil.getAxeScore(stack);
   }

   private static float meleeScore(ItemStack stack) {
      if (stack == null || stack.isEmpty()
         || !(dev.southside.utils.ItemKinds.isSword(stack.getItem())) && !ItemUtil.isSharpness8To49Axe(stack)) {
         return 0.0F;
      }
      double baseDamage = mc.player.getAttributes().hasAttribute(Attributes.ATTACK_DAMAGE)
         ? mc.player.getAttributeBaseValue(Attributes.ATTACK_DAMAGE) : 0.0;
      float score = 0.0F;
      score += (float)stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY)
         .compute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE, baseDamage, EquipmentSlot.MAINHAND);
      int sharpness = EnchantmentUtil.getLevel(Enchantments.SHARPNESS, stack);
      if (sharpness > 0) {
         score += 1.25F * sharpness;
      }
      return score;
   }

   private static float bowScore(InvManager manager, ItemStack stack) {
      if (stack == null || stack.isEmpty()) {
         return 0.0F;
      }
      if (stack.getItem() instanceof CrossbowItem) {
         return StealerItemUtil.getCrossbowScore(stack);
      }
      if (!(stack.getItem() instanceof BowItem)) {
         return 0.0F;
      }
      if (manager.bowPriority.isMode("Power Bow")) {
         return StealerItemUtil.getBowScore(stack);
      }
      if (manager.bowPriority.isMode("Punch Bow")) {
         return StealerItemUtil.getBowScoreWithPunchWeight(stack);
      }
      return Math.max(StealerItemUtil.getBowScore(stack), StealerItemUtil.getBowScoreWithPunchWeight(stack));
   }

   private static int inventorySlot(Slider setting) {
      return (int)(setting.getValue().floatValue() - 1.0F);
   }

   private static int toScreenSlot(int inventorySlot) {
      if (inventorySlot < 0) {
         return -1;
      }
      int slotCount = mc.player.containerMenu.slots.size();
      return inventorySlot < 9 ? slotCount - 9 + inventorySlot : slotCount - 45 + inventorySlot;
   }

   private static int findInventoryStack(ItemStack stack) {
      if (stack != null) {
         for (int slot = 0; slot < mc.player.getInventory().getNonEquipmentItems().size(); slot++) {
            if (mc.player.getInventory().getNonEquipmentItems().get(slot) == stack) {
               return slot;
            }
         }
      }
      return -1;
   }

   private static int findContainerSlot(Predicate<ItemStack> predicate) {
      for (Slot slot : mc.player.containerMenu.slots) {
         if (slot.container != mc.player.getInventory() && predicate.test(slot.getItem())) {
            return slot.index;
         }
      }
      return -1;
   }

   private static int findContainerItem(Item item) {
      return item == null ? -1 : findContainerSlot(stack -> !stack.isEmpty() && stack.getItem().equals(item));
   }

   private static int findContainerStack(ItemStack stack) {
      return stack == null ? -1 : findContainerSlot(candidate -> !candidate.isEmpty() && candidate.equals(stack));
   }

   private static int findContainerOrInventoryItem(Item item) {
      int slot = findContainerItem(item);
      return slot != -1 ? slot : toScreenSlot(InventoryItemSearch.findSlotWithItem(0, mc.player.getInventory().getNonEquipmentItems().size(), item));
   }

   private static int findSwapBufferSlot() {
      for (int slot = 0; slot < mc.player.getInventory().getContainerSize(); slot++) {
         if (slot != 8 && mc.player.getInventory().getItem(slot).isEmpty()) {
            return slot;
         }
      }
      return -1;
   }

   private static boolean swapAndQuickMove(int syncId, int sourceSlot, int hotbarSlot) {
      if (mc.gameMode == null || mc.player == null || hotbarSlot < 0 || hotbarSlot > 8) {
         return false;
      }
      click(syncId, sourceSlot, hotbarSlot, ClickType.SWAP);
      if (mc.player.containerMenu == null) {
         return false;
      }
      Slot slot = mc.player.containerMenu.getSlot(sourceSlot);
      if (slot != null && !slot.getItem().isEmpty()) {
         click(syncId, sourceSlot, 0, ClickType.QUICK_MOVE);
      }
      return true;
   }

   public BlockHitResult raycastChestFromRotation() {
      if (mc.player == null || mc.level == null) {
         return null;
      }
      Rotation rotation = RotationUtils.getRotation();
      float tickDelta = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
      Vec3 point = mc.player.getEyePosition(tickDelta);
      Vec3 direction = mc.player.getViewVector(tickDelta);
      if (rotation != null) {
         float yawCos = Mth.cos(-rotation.yaw * (float)(Math.PI / 180.0));
         float yawSin = Mth.sin(-rotation.yaw * (float)(Math.PI / 180.0));
         float pitchCos = Mth.cos(rotation.pitch * (float)(Math.PI / 180.0));
         float pitchSin = Mth.sin(rotation.pitch * (float)(Math.PI / 180.0));
         direction = new Vec3(yawSin * pitchCos, -pitchSin, yawCos * pitchCos);
      }
      Vec3 step = direction.scale(0.1);
      for (int sample = 0; sample <= (int)(4.5 / 0.1); sample++) {
         BlockPos position = new BlockPos((int)Math.floor(point.x), (int)Math.floor(point.y), (int)Math.floor(point.z));
         var block = mc.level.getBlockState(position).getBlock();
         if ((block instanceof ChestBlock || block instanceof EnderChestBlock || block instanceof ShulkerBoxBlock)
            && point.x >= position.getX() + 0.1 && point.x <= position.getX() + 0.9
            && point.y >= position.getY() + 0.1 && point.y <= position.getY() + 0.9
            && point.z >= position.getZ() + 0.1 && point.z <= position.getZ() + 0.9) {
            return ClientRayTraceUtil.getFacedContainerBlock(mc.player.getYRot(), mc.player.getXRot());
         }
         point = point.add(step);
      }
      return null;
   }

   private enum OperationType {
      MOVE_TO_INVENTORY,
      MOVE_TO_OFFHAND,
      QUICK_MOVE,
      SWAP_TO_HOTBAR
   }

   private record SlotOperation(int sourceSlot, int targetSlot, OperationType type, ItemStack stack) {}
}

