/*
 * Slot mapping adapted from Meteor Client v0.5.8 SlotUtils.
 * Copyright (c) Meteor Development.
 * https://github.com/MeteorDevelopment/meteor-client
 */
package dev.southside.utils.player;

import dev.southside.utils.MinecraftInstance;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.animal.equine.AbstractChestedHorse;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.animal.equine.Horse;
import net.minecraft.world.entity.animal.equine.Llama;
import net.minecraft.world.entity.animal.equine.SkeletonHorse;
import net.minecraft.world.entity.animal.equine.ZombieHorse;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.BeaconMenu;
import net.minecraft.world.inventory.BlastFurnaceMenu;
import net.minecraft.world.inventory.BrewingStandMenu;
import net.minecraft.world.inventory.CartographyTableMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.DispenserMenu;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.inventory.FurnaceMenu;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.inventory.HopperMenu;
import net.minecraft.world.inventory.HorseInventoryMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.LecternMenu;
import net.minecraft.world.inventory.LoomMenu;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.inventory.ShulkerBoxMenu;
import net.minecraft.world.inventory.SmokerMenu;
import net.minecraft.world.inventory.StonecutterMenu;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.AirBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CactusBlock;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.CarpetBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.ScaffoldingBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.SugarCaneBlock;
import net.minecraft.world.level.block.TntBlock;
import net.minecraft.world.level.block.TorchBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;
import dev.southside.mixin.accessors.ICreativeInventoryScreen;
import dev.southside.mixin.accessors.IHorseScreenHandler;

public class SlotUtils implements MinecraftInstance {
   public static final int HOTBAR_START = 0;
   public static final int HOTBAR_END = 8;
   public static final int OFFHAND = 45;
   public static final int MAIN_START = 9;
   public static final int MAIN_END = 35;
   public static final int ARMOR_START = 36;
   public static final int ARMOR_END = 39;

   public static int toScreenSlot(int inventorySlot) {
      if (client.player == null) {
         return -1;
      }
      AbstractContainerMenu handler = client.player.containerMenu;
      if (handler instanceof InventoryMenu) {
         return mapPlayerInventorySlot(inventorySlot);
      } else if (handler instanceof CreativeModeInventoryScreen.ItemPickerMenu) {
         return mapCreativeSlot(inventorySlot);
      } else if (handler instanceof ChestMenu container) {
         return mapContainerSlotByRows(inventorySlot, container.getRowCount());
      } else if (handler instanceof CraftingMenu) {
         return mapCraftingSlot(inventorySlot);
      } else if (handler instanceof FurnaceMenu || handler instanceof BlastFurnaceMenu || handler instanceof SmokerMenu) {
         return mapFurnaceLikeSlot(inventorySlot);
      } else if (handler instanceof DispenserMenu) {
         return mapGeneric3x3Slot(inventorySlot);
      } else if (handler instanceof EnchantmentMenu) {
         return mapEnchantmentSlot(inventorySlot);
      } else if (handler instanceof BrewingStandMenu) {
         return mapBrewingStandSlot(inventorySlot);
      } else if (handler instanceof MerchantMenu) {
         return mapMerchantSlot(inventorySlot);
      } else if (handler instanceof BeaconMenu) {
         return mapBeaconSlot(inventorySlot);
      } else if (handler instanceof AnvilMenu) {
         return mapAnvilSlot(inventorySlot);
      } else if (handler instanceof HopperMenu) {
         return mapHopperSlot(inventorySlot);
      } else if (handler instanceof ShulkerBoxMenu) {
         return mapContainerSlotByRows(inventorySlot, 3);
      } else if (handler instanceof HorseInventoryMenu) {
         return mapHorseSlot(handler, inventorySlot);
      } else if (handler instanceof CartographyTableMenu) {
         return mapCartographySlot(inventorySlot);
      } else if (handler instanceof GrindstoneMenu) {
         return mapGrindstoneSlot(inventorySlot);
      } else if (handler instanceof LecternMenu) {
         return -1;
      } else if (handler instanceof LoomMenu) {
         return mapLoomSlot(inventorySlot);
      } else if (handler instanceof StonecutterMenu) {
         return mapStonecutterSlot(inventorySlot);
      }
      return -1;
   }

   public static boolean isArmor(int slot) {
      return slot >= ARMOR_START && slot <= ARMOR_END;
   }

   private static int mapStorageSlots(int inventorySlot, int containerSlots) {
      if (isHotbar(inventorySlot)) {
         return containerSlots + 27 + inventorySlot;
      }
      return isMain(inventorySlot) ? containerSlots + inventorySlot - MAIN_START : -1;
   }

   public static int mapStonecutterSlot(int slot) {
      return mapStorageSlots(slot, 2);
   }

   public static int mapPlayerInventorySlot(int slot) {
      if (isHotbar(slot)) {
         return 36 + slot;
      }
      return isArmor(slot) ? 5 + slot - ARMOR_START : slot;
   }

   public static int mapBeaconSlot(int slot) {
      return mapStorageSlots(slot, 1);
   }

   public static boolean isFullCubeBlock(Block block) {
      BlockState defaultState = block.defaultBlockState();
      if (!(block instanceof FallingBlock)
         && !(block instanceof AirBlock)
         && !(block instanceof LiquidBlock)
         && !(block instanceof ScaffoldingBlock)
         && !(block instanceof TorchBlock)
         && !(block instanceof CarpetBlock)
         && !(block instanceof DoorBlock)
         && !(block instanceof TrapDoorBlock)
         && !(block instanceof FenceBlock)
         && !(block instanceof WallBlock)
         && !(block instanceof IronBarsBlock)
         && !(block instanceof SlabBlock)
         && !(block instanceof StairBlock)
         && !(block instanceof VegetationBlock)
         && !(block instanceof SugarCaneBlock)
         && !(block instanceof TntBlock)
         && !(block instanceof CactusBlock)
         && !(block instanceof CampfireBlock)) {
         VoxelShape collisionShape = defaultState.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
         return Block.isShapeFullBlock(collisionShape);
      } else {
         return false;
      }
   }

   public static int mapCraftingSlot(int slot) {
      return mapStorageSlots(slot, 10);
   }

   public static boolean isGoodForBridging(Item item) {
      return item instanceof BlockItem blockItem && isFullCubeBlock(blockItem.getBlock());
   }

   public static int mapContainerSlotByRows(int slot, int rows) {
      return mapStorageSlots(slot, rows * 9);
   }

   public static boolean isHotbar(int slot) {
      return slot >= HOTBAR_START && slot <= HOTBAR_END;
   }

   public static int mapGrindstoneSlot(int slot) {
      return mapStorageSlots(slot, 3);
   }

   public static int mapAnvilSlot(int slot) {
      return mapStorageSlots(slot, 3);
   }

   public static int mapGeneric3x3Slot(int slot) {
      return mapStorageSlots(slot, 9);
   }

   public static int mapLoomSlot(int slot) {
      return mapStorageSlots(slot, 4);
   }

   public static int mapHopperSlot(int slot) {
      return mapStorageSlots(slot, 5);
   }

   public static int mapEnchantmentSlot(int slot) {
      return mapStorageSlots(slot, 2);
   }

   public static int mapCreativeSlot(int slot) {
      return client.screen instanceof CreativeModeInventoryScreen
            && ICreativeInventoryScreen.getSelectedTab() == BuiltInRegistries.CREATIVE_MODE_TAB.getValue(CreativeModeTabs.INVENTORY)
         ? mapPlayerInventorySlot(slot)
         : -1;
   }

   public static int mapFurnaceLikeSlot(int slot) {
      return mapStorageSlots(slot, 3);
   }

   public static int mapMerchantSlot(int slot) {
      return mapStorageSlots(slot, 3);
   }

   public static int mapBrewingStandSlot(int slot) {
      return mapStorageSlots(slot, 5);
   }

   public static boolean isMain(int slot) {
      return slot >= MAIN_START && slot <= MAIN_END;
   }

   public static int mapCartographySlot(int slot) {
      return mapStorageSlots(slot, 3);
   }

   public static int mapHorseSlot(AbstractContainerMenu screenHandler, int slot) {
      net.minecraft.world.entity.LivingEntity entity = ((IHorseScreenHandler)screenHandler).getEntity();
      if (entity instanceof Llama llamaEntity) {
         return mapStorageSlots(slot, 3 + 3 * llamaEntity.getStrength());
      } else if (entity instanceof Horse || entity instanceof SkeletonHorse || entity instanceof ZombieHorse) {
         return mapStorageSlots(slot, 2);
      } else if (entity instanceof AbstractChestedHorse donkey) {
         return mapStorageSlots(slot, donkey.hasChest() ? 17 : 2);
      }
      return -1;
   }
}
