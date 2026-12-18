package dev.southside.render;

import dev.southside.Southside;
import dev.southside.module.ModuleManager;
import dev.southside.module.impl.combat.KillAura;
import dev.southside.module.impl.render.OldHitting;

public final class LegacyBlockingAnimation {
   private LegacyBlockingAnimation() {
   }

   public static boolean isActive() {
      ModuleManager moduleManager = Southside.INSTANCE.getModuleManager();
      if (!moduleManager.getModuleByClass(OldHitting.class).isEnabled()) {
         return false;
      }
      return moduleManager.getModuleByClass(KillAura.class).isEnabled() && KillAura.isBlockingAnimationActive();
   }
}
