package cc.polyfrost.oneconfig.libs.universal;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.screens.Screen;
import org.lwjgl.glfw.GLFW;

public final class UKeyboard {
   public static final int MOUSE_BUTTON_OFFSET = -100;

   private UKeyboard() {
   }

   public static boolean isKeyDown(int keyCode) {
      if (keyCode == 0 || keyCode == -1) {
         return false;
      } else if (keyCode <= -96) {
         int mouseButton = keyCode - MOUSE_BUTTON_OFFSET;
         return GLFW.glfwGetMouseButton(UMinecraft.getWindowHandle(), mouseButton) == GLFW.GLFW_PRESS;
      } else {
         return InputConstants.isKeyDown(net.minecraft.client.Minecraft.getInstance().getWindow(), keyCode);
      }
   }

   public static boolean isCtrlKeyDown() {
      return isKeyDown(GLFW.GLFW_KEY_LEFT_CONTROL) || isKeyDown(GLFW.GLFW_KEY_RIGHT_CONTROL);
   }

   public static boolean isShiftKeyDown() {
      return isKeyDown(GLFW.GLFW_KEY_LEFT_SHIFT) || isKeyDown(GLFW.GLFW_KEY_RIGHT_SHIFT);
   }

   public static boolean isAltKeyDown() {
      return isKeyDown(GLFW.GLFW_KEY_LEFT_ALT) || isKeyDown(GLFW.GLFW_KEY_RIGHT_ALT);
   }

   public static boolean isKeyComboCtrlX(int keyCode) {
      return keyCode == GLFW.GLFW_KEY_X && isCtrlKeyDown() && !isShiftKeyDown() && !isAltKeyDown();
   }

   public static boolean isCopy(int key) { return key == GLFW.GLFW_KEY_C && isCtrlKeyDown(); }
   public static boolean isPaste(int key) { return key == GLFW.GLFW_KEY_V && isCtrlKeyDown(); }
   public static boolean isSelectAll(int key) { return key == GLFW.GLFW_KEY_A && isCtrlKeyDown(); }
   public static boolean isCut(int key) { return key == GLFW.GLFW_KEY_X && isCtrlKeyDown(); }

   public static String getKeyName(int keyCode, int scanCode) {
      if (keyCode <= -96) {
         int mouseButton = keyCode - MOUSE_BUTTON_OFFSET;
         return switch (mouseButton) {
            case 0 -> "Mouse Left";
            case 1 -> "Mouse Right";
            case 2 -> "Mouse Middle";
            default -> "Mouse " + (mouseButton + 1);
         };
      }
      return InputConstants.getKey(new net.minecraft.client.input.KeyEvent(keyCode, scanCode, 0)).getDisplayName().getString();
   }
}
