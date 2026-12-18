package cc.polyfrost.oneconfig.libs.universal;

public class UMouse {
   public static final class Raw {
      public static double getX() {
         return UMinecraft.getMinecraft().mouseHandler.xpos();
      }

      public static double getY() {
         return UMinecraft.getMinecraft().mouseHandler.ypos();
      }
   }
}
