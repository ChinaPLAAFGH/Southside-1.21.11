package dev.southside.module.impl.client;

import cc.polyfrost.oneconfig.config.options.impl.Dropdown;
import cc.polyfrost.oneconfig.config.options.impl.Slider;
import cc.polyfrost.oneconfig.config.options.impl.Switch;
import dev.southside.module.Category;
import dev.southside.module.Module;

public class ClientSettings extends Module {
   public final Switch customMainMenu = new Switch("Custom Main Menu",
      "Animated main menu only; all other screens keep their original interface", true);
   public static final Dropdown soundStyle = new Dropdown("Sound Style", "Default", "None", "Default", "Piano", "Sigma");
   public static final Slider soundVolume = new Slider("Volume", 1, 0.1, 1, 0.01);
   public static final Dropdown progressBarStyle = new Dropdown("ProgressBar Style", "Simple", "Simple", "Classic");
   public static final Slider progressBarOffset = new Slider("ProgressBar Y Offset", 20, 0, 200, 1);

   public ClientSettings() {
      super(Category.Client, "ClientSettings", "Setting for Client");
   }

   @Override
   public void initPostRunnable() {
      super.initPostRunnable();
      hideIf(soundVolume.getLabel(), () -> soundStyle.isMode("None"));
   }

   @Override
   public void onEnable() {
      setEnabled(false);
   }
}
