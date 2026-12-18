package dev.southside.module.impl.player;

import cc.polyfrost.oneconfig.config.options.impl.Switch;
import dev.southside.Southside;
import dev.southside.event.events.PlayerTickEvent;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.module.impl.world.Scaffold;
import dev.southside.orbit.EventHandler;
import dev.southside.utils.network.PacketUtils;
import dev.southside.utils.player.MovementUtils;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket.Action;

public class Stuck extends Module {
   public final Switch disableScaffold = new Switch("Disable Scaffold", false);
   public final Switch infinite = new Switch("Infnite", false);

   public Stuck() {
      super(Category.Player, "Stuck", "你会被定住");
   }

   @Override
   public void onEnable() {
      super.onEnable();
      if (disableScaffold.getValue() && Southside.INSTANCE != null) {
         Scaffold scaffold = Southside.INSTANCE.getModuleManager().getModuleByClass(Scaffold.class);
         if (scaffold.isEnabled()) {
            scaffold.setEnabled(false);
         }
      }
   }

   @EventHandler
   public void onPlayerTick(PlayerTickEvent event) {
      if (mc.player == null || mc.level == null) {
         return;
      }
      int movementPackets = PacketUtils.movementPacketsSincePositionUpdate;
      if (infinite.getValue() && movementPackets % 60 == 0) {
         mc.getConnection().send(new ServerboundPlayerCommandPacket(mc.player, Action.START_FALL_FLYING));
      }
      if ((infinite.getValue() || movementPackets < 19)
         && !MovementUtils.externalOverride && mc.player.getDeltaMovement() != null) {
         MovementUtils.cancelMove();
      }
   }
}
