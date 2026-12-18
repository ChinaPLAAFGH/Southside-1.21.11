package dev.southside.mixininterfaces;

public interface IMinecraftClient {
   boolean hasTicked();

   int getInitialTickCount();

   void setScreenCloseFlag(boolean screenClosed);

   boolean getScreenCloseFlag();

   void useItem();

   void setAttackCooldown(int cooldownTicks);

   void attack();
}
