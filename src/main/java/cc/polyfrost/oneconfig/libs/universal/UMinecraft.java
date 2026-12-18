package cc.polyfrost.oneconfig.libs.universal;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.multiplayer.ClientLevel;

public class UMinecraft {
   public static Minecraft getMinecraft() {
      return Minecraft.getInstance();
   }

   public static ClientLevel getWorld() {
      return getMinecraft().level;
   }

   public static Options getSettings() {
      return getMinecraft().options;
   }

   public static long getWindowHandle() {
      return getMinecraft().getWindow().handle();
   }

   public static int getGuiScale() {
      return getGuiScaleValue();
   }

   private static int getGuiScaleValue() {
      return getSettings().guiScale().get();
   }

   public static void setGuiScale(int value) {
      setGuiScaleValue(value);
   }

   public static void setGuiScaleValue(int value) {
      getSettings().guiScale().set(value);
   }
}
