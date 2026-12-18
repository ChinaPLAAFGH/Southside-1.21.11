package dev.southside.module.impl.world;

import cc.polyfrost.oneconfig.config.options.impl.Slider;
import dev.southside.orbit.EventHandler;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import dev.southside.event.events.PlayerTickEvent;
import dev.southside.module.Category;
import dev.southside.module.Module;

public class FastPlace extends Module {
   public Slider placementDelay = new Slider("Speed", 1, 0, 6, 1);

   public FastPlace() {
      super(Category.World, "FastPlace", "快速放方块");
   }

   @EventHandler
   public void onPlayerTick(PlayerTickEvent event) {
      if (minecraftClient.player == null) {
         return;
      }
      Item mainHandItem = minecraftClient.player.getMainHandItem().getItem();
      Item offHandItem = minecraftClient.player.getOffhandItem().getItem();
      if (mainHandItem instanceof BlockItem || offHandItem instanceof BlockItem) {
         minecraftClient.rightClickDelay = Math.min(minecraftClient.rightClickDelay, this.placementDelay.getValue().intValue());
      }
   }
}
