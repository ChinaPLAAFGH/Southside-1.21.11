package dev.southside.utils.compat;

import net.minecraft.client.gui.screens.Screen;

public class IasAccountScreenFactory {
   public static Screen createAccountScreen(Screen parentScreen) {
      try {
         Class<?> accountScreenClass = Class.forName("ru.vidtu.ias.screen.AccountScreen");
         return (Screen)accountScreenClass.getConstructor(Screen.class).newInstance(parentScreen);
      } catch (Exception exception) {
         return null;
      }
   }
}
