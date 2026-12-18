package dev.southside.module.impl.player;

import cc.polyfrost.oneconfig.config.options.impl.Dropdown;
import dev.southside.Southside;
import dev.southside.event.events.MouseButtonEvent;
import dev.southside.event.events.RotationEvent;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.orbit.EventHandler;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Items;
import org.lwjgl.glfw.GLFW;

public class KeyPearl extends Module {
   public final Dropdown keyModes = new Dropdown("Key Modes", "Mouse3", "Mouse3", "Mouse4", "Middle");

   private int previousSlot = -1;
   private int boundMouseButton;
   private boolean mouseDown;
   private boolean pearlSelected;
   private boolean selectPending;
   private boolean releasePending;

   public KeyPearl() {
      super(Category.Player, "KeyPearl");
   }

   @EventHandler
   public void onMouseButton(MouseButtonEvent event) {
      if (mc.player == null || mc.level == null) {
         return;
      }
      boundMouseButton = switch (keyModes.getMode()) {
         case "Mouse3" -> 3;
         case "Mouse4" -> 4;
         case "Middle" -> GLFW.GLFW_MOUSE_BUTTON_MIDDLE;
         default -> boundMouseButton;
      };
      if (event.getButton() != boundMouseButton) {
         return;
      }
      if (event.getAction() == GLFW.GLFW_PRESS) {
         selectPending = true;
         mouseDown = true;
      } else if (event.getAction() == GLFW.GLFW_RELEASE && mouseDown) {
         releasePending = true;
         mouseDown = false;
      }
   }

   @EventHandler(priority = -7891)
   public void onRotation(RotationEvent event) {
      if (mc.player == null) {
         return;
      }
      if (selectPending) {
         selectPearl();
         event.setDisableRotation(true);
         selectPending = false;
      }
      if (mc.player.getMainHandItem().is(Items.ENDER_PEARL)) {
         event.setDisableRotation(true);
      }
      if (releasePending) {
         throwPearlAndRestore();
         event.setDisableRotation(true);
         releasePending = false;
      }
   }

   private void selectPearl() {
      previousSlot = mc.player.getInventory().getSelectedSlot();
      for (int slot = 0; slot < 9; slot++) {
         if (mc.player.getInventory().getItem(slot).getItem() == Items.ENDER_PEARL) {
            mc.player.getInventory().setSelectedSlot(slot);
            pearlSelected = true;
            return;
         }
      }
   }

   private void throwPearlAndRestore() {
      if (!pearlSelected || previousSlot == -1) {
         return;
      }
      try {
         InteractionResult result = mc.gameMode == null ? InteractionResult.FAIL
            : mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
         if (result.consumesAction()) {
            mc.player.swing(InteractionHand.MAIN_HAND);
         }
      } finally {
         mc.player.getInventory().setSelectedSlot(previousSlot);
         pearlSelected = false;
         previousSlot = -1;
      }
   }

   public static boolean isPearlActionPending() {
      KeyPearl module = Southside.INSTANCE.getModuleManager().getModuleByClass(KeyPearl.class);
      return module.isEnabled() && (module.pearlSelected || module.selectPending || module.releasePending);
   }
}
