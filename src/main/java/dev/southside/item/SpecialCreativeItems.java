package dev.southside.item;

import dev.southside.Southside;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.bus.api.IEventBus;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.CreativeModeTab.TabVisibility;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;

public final class SpecialCreativeItems {
   private static final String OP_KIT_RESOURCE = "/assets/southside/items/two_b_op_kit.nbt";

   private SpecialCreativeItems() {
   }

   public static void register(IEventBus modBus) {
      DeferredRegister<CreativeModeTab> tabs = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, "southside");
      CompoundTag opKit = loadOpKit();
      tabs.register("special_items", () -> CreativeModeTab.builder()
         .title(Component.translatable("itemGroup.southside.special_items"))
         .icon(Items.BARRIER::getDefaultInstance)
         .displayItems((context, entries) -> {
            // Use vanilla stacks and let the server enforce its normal creative and operator rules.
            for (Item item : new Item[] {
               Items.BARRIER, Items.LIGHT, Items.STRUCTURE_VOID, Items.STRUCTURE_BLOCK, Items.JIGSAW,
               Items.COMMAND_BLOCK, Items.CHAIN_COMMAND_BLOCK, Items.REPEATING_COMMAND_BLOCK,
               Items.COMMAND_BLOCK_MINECART, Items.DEBUG_STICK, Items.KNOWLEDGE_BOOK, Items.PETRIFIED_OAK_SLAB,
               Items.SPAWNER, Items.TRIAL_SPAWNER, Items.VAULT, Items.BEDROCK, Items.END_PORTAL_FRAME
            }) {
               entries.accept(item, TabVisibility.PARENT_TAB_ONLY);
            }
            if (opKit != null) {
               ItemStack.CODEC.parse(context.holders().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE), opKit).result()
                  .filter(stack -> !stack.isEmpty())
                  .ifPresent(stack -> entries.accept(stack.copyWithCount(1), TabVisibility.PARENT_TAB_ONLY));
            }
         })
         .build());
      tabs.register(modBus);
   }

   private static CompoundTag loadOpKit() {
      try (var resource = SpecialCreativeItems.class.getResourceAsStream(OP_KIT_RESOURCE)) {
         if (resource == null) {
            throw new IOException("Missing resource: " + OP_KIT_RESOURCE);
         }
         return NbtIo.read(new DataInputStream(new BufferedInputStream(resource)),
            NbtAccounter.create(1024 * 1024));
      } catch (IOException exception) {
         Southside.LOGGER.warn("Could not load the hidden items kit", exception);
         return null;
      }
   }
}
