package dev.southside.module.impl.client;

import dev.southside.Southside;
import dev.southside.event.events.MouseButtonEvent;
import dev.southside.event.events.SetWorldEvent;
import dev.southside.event.events.TickEvent;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.module.impl.combat.KillAura;
import dev.southside.orbit.EventHandler;
import dev.southside.player.FriendManager;
import dev.southside.utils.misc.TimerUtil;
import net.minecraft.ChatFormatting;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;
import org.lwjgl.glfw.GLFW;

public class MCF extends Module {
   private final TimerUtil clickTimer = new TimerUtil();
   private boolean middleClickPending;

   public MCF() {
      super(Category.Client, "MCF", "鼠标中键添加Friend");
   }

   @EventHandler
   public void onTick(TickEvent event) {
      if (!middleClickPending) {
         return;
      }
      middleClickPending = false;
      if (!mc.isWindowActive() || mc.screen != null || mc.player == null
         || mc.level == null || !clickTimer.hasElapsed(200.0)) {
         return;
      }
      clickTimer.reset();

      KillAura killAura = Southside.INSTANCE.getModuleManager().getModuleByClass(KillAura.class);
      if (killAura.isEnabled() && KillAura.target != null) {
         return;
      }
      if (mc.hitResult instanceof EntityHitResult hit && hit.getEntity() instanceof Player player) {
         String name = ChatFormatting.stripFormatting(player.getName().getString());
         if (name == null || name.isBlank()) {
            return;
         }
         FriendManager friends = Southside.INSTANCE.getFriendManager();
         if (friends.friends.contains(name)) {
            friends.removeFriend(name);
            sendChatPrefix("Removed " + name + " from friends");
         } else {
            friends.addFriend(name);
            sendChatPrefix("Added " + name + " to friends");
         }
      }
   }

   @EventHandler
   public void onMouseButton(MouseButtonEvent event) {
      if (event.getButton() == GLFW.GLFW_MOUSE_BUTTON_MIDDLE && event.getAction() == GLFW.GLFW_RELEASE) {
         middleClickPending = true;
      }
   }

   @EventHandler
   public void onSetWorld(SetWorldEvent event) {
      middleClickPending = false;
   }

   @Override
   public void onDisable() {
      middleClickPending = false;
      super.onDisable();
   }
}
