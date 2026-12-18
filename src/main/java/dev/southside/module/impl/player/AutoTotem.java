package dev.southside.module.impl.player;

import cc.polyfrost.oneconfig.config.options.impl.Slider;
import dev.southside.event.events.PlayerTickEvent;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.orbit.EventHandler;
import dev.southside.utils.network.PacketUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Items;

public class AutoTotem extends Module {
   public final Slider health = new Slider("Health", 3, 0, 20);

   private int previousSlot = -1;
   private boolean swapPending;

   public AutoTotem() {
      super(Category.Player, "AutoTotem");
   }

   @EventHandler
   public void onPlayerTick(PlayerTickEvent event) {
      if (mc.player == null || mc.gameMode == null) {
         return;
      }
      if (hasOffhandTotem()) {
         if (previousSlot != -1) {
            mc.player.getInventory().setSelectedSlot(previousSlot);
            previousSlot = -1;
         }
         swapPending = false;
         return;
      }
      int totemSlot = needsTotem() ? findTotemSlot() : -1;
      if (totemSlot == -1) {
         cancelSwap();
      } else {
         equipTotem(totemSlot);
      }
   }

   private boolean needsTotem() {
      float absorption = mc.player.hasEffect(MobEffects.ABSORPTION) ? mc.player.getAbsorptionAmount() : 0.0F;
      return mc.player.getHealth() + absorption <= health.getValue().doubleValue()
         || mc.player.fallDistance > 10.0F && !mc.player.isFallFlying();
   }

   private int findTotemSlot() {
      if (mc.player.getMainHandItem().getItem() == Items.TOTEM_OF_UNDYING) {
         return mc.player.getInventory().getSelectedSlot();
      }
      for (int slot = 0; slot < 9; slot++) {
         if (mc.player.getInventory().getItem(slot).getItem() == Items.TOTEM_OF_UNDYING) {
            return slot;
         }
      }
      return -1;
   }

   private void equipTotem(int slot) {
      if (previousSlot == -1) {
         previousSlot = mc.player.getInventory().getSelectedSlot();
      }
      if (mc.player.getInventory().getSelectedSlot() != slot) {
         mc.player.getInventory().setSelectedSlot(slot);
         mc.gameMode.ensureHasSentCarriedItem();
      }
      if (!swapPending && mc.player.getInventory().getSelectedSlot() == slot) {
         swapPending = true;
         PacketUtils.sendPacketNoEvent(new ServerboundPlayerActionPacket(Action.SWAP_ITEM_WITH_OFFHAND, BlockPos.ZERO, Direction.DOWN));
      }
   }

   private boolean hasOffhandTotem() {
      return mc.player.getOffhandItem().getItem() == Items.TOTEM_OF_UNDYING;
   }

   private void cancelSwap() {
      if (!hasOffhandTotem()) {
         swapPending = false;
      }
      previousSlot = -1;
   }
}
