package cc.polyfrost.oneconfig.libs.universal;

public class UResolution {
   public static float getScaleFactor() {
      return (float)UMinecraft.getMinecraft().getWindow().getGuiScale();
   }

   public static int getScaledWidth() {
      return UMinecraft.getMinecraft().getWindow().getGuiScaledWidth();
   }

   public static int getScaledHeight() {
      return UMinecraft.getMinecraft().getWindow().getGuiScaledHeight();
   }

   public static int getWindowWidth() {
      return UMinecraft.getMinecraft().getWindow().getWidth();
   }

   public static int getWindowHeight() {
      return UMinecraft.getMinecraft().getWindow().getHeight();
   }

   public static int getViewportWidth() {
      return UMinecraft.getMinecraft().getWindow().getWidth();
   }

   public static int getViewportHeight() {
      return UMinecraft.getMinecraft().getWindow().getHeight();
   }
}
