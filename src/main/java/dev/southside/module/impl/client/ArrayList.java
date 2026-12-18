package dev.southside.module.impl.client;

import cc.polyfrost.oneconfig.config.options.impl.HUD;
import dev.southside.gui.hud.ArrayListHud;
import dev.southside.module.Category;
import dev.southside.module.Module;

public class ArrayList extends Module {
   public final HUD hudSetting = new HUD("ArrayList", new ArrayListHud(0.0F, 0.0F, 1.0F));

   public ArrayList() {
      super(Category.Client, "ArrayList", true);
   }

   @Override
   public void initPostRunnable() {
      super.initPostRunnable();
      ArrayListHud hud = (ArrayListHud) hudSetting.getValue();
      hideIf(hud.customColorA.getLabel(), () -> !hud.color.isMode("Custom"));
      hideIf(hud.customColorB.getLabel(), () -> !hud.color.isMode("Custom"));
      hideIf(hud.customSpeed.getLabel(), () -> !hud.color.isMode("Custom"));
      hideIf(ArrayListHud.removeShadow.getLabel(), ArrayList::isSigmaJelloMode);
      hideIf(ArrayListHud.showSuffix.getLabel(), ArrayList::isSigmaJelloMode);
      hideIf(ArrayListHud.background.getLabel(), ArrayList::isSigmaJelloMode);
      hideIf(ArrayListHud.roundBackground.getLabel(), () -> !ArrayListHud.background.getValue() || isSigmaJelloMode());
      addListener(hud.customColorA.getLabel(), hud::updateGradient);
      addListener(hud.customColorB.getLabel(), hud::updateGradient);
   }

   private static boolean isSigmaJelloMode() {
      return ArrayListHud.modeSetting.isMode("SigmaJello");
   }
}
