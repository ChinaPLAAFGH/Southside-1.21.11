package dev.southside.manager;

import dev.southside.Southside;
import dev.southside.module.ModuleManager;
import dev.southside.module.impl.combat.BedAura;
import dev.southside.module.impl.combat.KillAura;
import dev.southside.module.impl.combat.Velocity;
import dev.southside.module.impl.player.InvManager;
import dev.southside.module.impl.player.Stealer;
import dev.southside.module.impl.world.ChestAura;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** Local participation, including servers that implement observers without spectator game mode. */
public final class GameplayState {
   private static volatile boolean serverObserver;
   private static boolean killAuraStopHandled;

   private GameplayState() {
   }

   public static boolean canAct() {
      Minecraft client = Minecraft.getInstance();
      return client.player != null && client.level != null && client.player.isAlive()
         && !client.player.isSpectator() && !serverObserver;
   }

   public static void resetSession() {
      serverObserver = false;
      killAuraStopHandled = false;
   }

   public static boolean isObserverMessage(Component message) {
      String text = ChatFormatting.stripFormatting(message.getString());
      return text != null && (text.strip().equals("你现在是观察者!") || text.strip().equals("你现在是观察者！"));
   }

   public static void onSystemMessage(Component message, boolean overlay) {
      if (!overlay && isObserverMessage(message)) {
         serverObserver = true;
         stopActions();
      }
   }

   public static void onGameMode(boolean spectator) {
      serverObserver = spectator;
      if (spectator) {
         stopActions();
      } else if (canAct()) {
         killAuraStopHandled = false;
      }
   }

   public static void tick() {
      Minecraft client = Minecraft.getInstance();
      if (client.player == null || client.level == null) {
         return;
      }
      if (!canAct() || client.player.tickCount <= 1) {
         stopActions();
      } else {
         killAuraStopHandled = false;
      }
   }

   public static void stopActions() {
      ModuleManager modules = Southside.INSTANCE.getModuleManager();
      if (modules == null) {
         return;
      }
      KillAura aura = modules.getModuleByClass(KillAura.class);
      if (aura != null && !killAuraStopHandled) {
         // Handle the transition once; a manual re-enable during the same
         // observer/death state must keep both the module and its targets active.
         killAuraStopHandled = true;
         aura.clearCombatState();
         if (aura.autoDisable.getValue()) aura.setEnabled(false);
      }
      Velocity velocity = modules.getModuleByClass(Velocity.class);
      if (velocity != null) velocity.reset();
      Stealer stealer = modules.getModuleByClass(Stealer.class);
      if (stealer != null) {
         stealer.resetLooting();
         if (stealer.autoDisable.getValue()) stealer.setEnabled(false);
      }
      InvManager inventory = modules.getModuleByClass(InvManager.class);
      if (inventory != null) {
         inventory.suspendManaging();
         if (inventory.autoDisable.getValue()) inventory.setEnabled(false);
      }
      BedAura bedAura = modules.getModuleByClass(BedAura.class);
      if (bedAura != null) bedAura.suspendMining();
      ChestAura chestAura = modules.getModuleByClass(ChestAura.class);
      if (chestAura != null) chestAura.pauseForCombat();
   }
}
