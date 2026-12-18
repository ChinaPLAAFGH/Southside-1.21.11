package dev.southside.utils.network;

import com.mojang.datafixers.util.Pair;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.network.protocol.game.ClientboundSetCursorItemPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.protocol.game.ClientboundSetEquipmentPacket;
import net.minecraft.network.protocol.game.ClientboundSetPlayerInventoryPacket;
import net.minecraft.network.syncher.SynchedEntityData.DataValue;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;

public final class ItemComponentSpoofer {
   private ItemComponentSpoofer() {
   }

   public static Packet<?> spoofPacket(Packet<?> packet) {
      if (packet instanceof ClientboundContainerSetContentPacket inventory) {
         return spoofInventory(inventory);
      }
      if (packet instanceof ClientboundContainerSetSlotPacket slotUpdate) {
         ItemStack replacement = spoofStack(slotUpdate.getItem());
         if (replacement != slotUpdate.getItem()) {
            return new ClientboundContainerSetSlotPacket(
               slotUpdate.getContainerId(), slotUpdate.getStateId(), slotUpdate.getSlot(), replacement
            );
         }
      }
      if (packet instanceof ClientboundSetPlayerInventoryPacket inventorySlot) {
         ItemStack replacement = spoofStack(inventorySlot.contents());
         if (replacement != inventorySlot.contents()) {
            return new ClientboundSetPlayerInventoryPacket(inventorySlot.slot(), replacement);
         }
      }
      if (packet instanceof ClientboundSetCursorItemPacket cursorUpdate) {
         ItemStack replacement = spoofStack(cursorUpdate.contents());
         if (replacement != cursorUpdate.contents()) {
            return new ClientboundSetCursorItemPacket(replacement);
         }
      }
      if (packet instanceof ClientboundSetEquipmentPacket equipment) {
         return spoofEquipmentUpdate(equipment);
      }
      if (packet instanceof ClientboundSetEntityDataPacket trackedData) {
         return spoofTrackerUpdate(trackedData);
      }
      return packet;
   }

   public static Packet<?> spoofTrackerUpdate(ClientboundSetEntityDataPacket packet) {
      boolean changed = false;
      List<DataValue<?>> entries = new ArrayList<>(packet.packedItems().size());
      for (DataValue<?> entry : packet.packedItems()) {
         if (entry.value() instanceof ItemStack original) {
            ItemStack replacement = spoofStack(original);
            if (replacement != original) {
               entries.add(replaceEntryStack(entry, replacement));
               changed = true;
               continue;
            }
         }
         entries.add(entry);
      }
      return changed ? new ClientboundSetEntityDataPacket(packet.id(), entries) : packet;
   }

   @SuppressWarnings("unchecked")
   public static DataValue<ItemStack> replaceEntryStack(DataValue<?> entry, ItemStack stack) {
      DataValue<ItemStack> itemEntry = (DataValue<ItemStack>)entry;
      return new DataValue<>(itemEntry.id(), itemEntry.serializer(), stack);
   }

   public static Packet<?> spoofEquipmentUpdate(ClientboundSetEquipmentPacket packet) {
      boolean changed = false;
      List<Pair<EquipmentSlot, ItemStack>> equipment = new ArrayList<>(packet.getSlots().size());
      for (Pair<EquipmentSlot, ItemStack> entry : packet.getSlots()) {
         ItemStack original = entry.getSecond();
         ItemStack replacement = spoofStack(original);
         equipment.add(Pair.of(entry.getFirst(), replacement));
         changed |= replacement != original;
      }
      return changed ? new ClientboundSetEquipmentPacket(packet.getEntity(), equipment) : packet;
   }

   public static Packet<?> spoofInventory(ClientboundContainerSetContentPacket packet) {
      boolean changed = false;
      List<ItemStack> contents = packet.items();
      NonNullList<ItemStack> replacements = NonNullList.withSize(contents.size(), ItemStack.EMPTY);
      for (int slot = 0; slot < contents.size(); slot++) {
         ItemStack original = contents.get(slot);
         ItemStack replacement = spoofStack(original);
         replacements.set(slot, replacement);
         changed |= replacement != original;
      }
      ItemStack cursor = packet.carriedItem();
      ItemStack replacementCursor = spoofStack(cursor);
      changed |= replacementCursor != cursor;
      return changed
         ? new ClientboundContainerSetContentPacket(packet.containerId(), packet.stateId(), replacements, replacementCursor)
         : packet;
   }

   public static ItemStack spoofStack(ItemStack stack) {
      if (stack == null || stack.isEmpty()) {
         return stack;
      }
      if (customDataContains(stack, "1.21 Mace")) {
         return createSpoofedStack(stack, Items.MACE);
      }
      if (customDataContains(stack, "1.21 Wind Charge")) {
         return createSpoofedStack(stack, Items.WIND_CHARGE);
      }
      return stack;
   }

   public static boolean customDataContains(ItemStack stack, String text) {
      CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
      return customData != null && !customData.isEmpty() && customData.copyTag().toString().contains(text);
   }

   public static ItemStack createSpoofedStack(ItemStack original, Item item) {
      ItemStack replacement = new ItemStack(item, original.getCount());
      copyComponents(original, replacement);
      return replacement;
   }

   public static void copyComponents(ItemStack source, ItemStack destination) {
      copyComponent(source, destination, DataComponents.CUSTOM_DATA);
      copyComponent(source, destination, DataComponents.LORE);
      copyComponent(source, destination, DataComponents.ENCHANTMENTS);
      copyComponent(source, destination, DataComponents.UNBREAKABLE);
      copyComponent(source, destination, DataComponents.ENCHANTMENT_GLINT_OVERRIDE);
      copyComponent(source, destination, DataComponents.REPAIR_COST);
      copyCustomName(source, destination);
   }

   public static <T> void copyComponent(ItemStack source, ItemStack destination, DataComponentType<T> type) {
      T value = source.get(type);
      if (value != null) {
         destination.set(type, value);
      }
   }

   public static void copyCustomName(ItemStack source, ItemStack destination) {
      Component customName = source.getCustomName();
      if (customName == null) {
         return;
      }
      String name = customName.getString();
      if (!name.contains("1.21 Mace") && !name.contains("1.21 Wind Charge")) {
         destination.set(DataComponents.CUSTOM_NAME, customName);
      }
   }
}
