package dev.southside.module;

public enum Category {
   Combat(ModuleCategory.COMBAT),
   Movement(ModuleCategory.MOVEMENT),
   World(ModuleCategory.WORLD),
   Player(ModuleCategory.PLAYER),
   Misc(ModuleCategory.MISC),
   Render(ModuleCategory.RENDER),
   Client(ModuleCategory.CLIENT);

   public final ModuleCategory moduleCategory;

   Category(ModuleCategory moduleCategory) {
      this.moduleCategory = moduleCategory;
   }

   public enum ModuleCategory {
      COMBAT(true, false),
      MOVEMENT(true, false),
      RENDER(true, false),
      WORLD(true, false),
      PLAYER(true, false),
      MISC(true, false),
      HUD(true, true),
      CONFIGS(false, true),
      LUA(true, true),
      CLIENT(true, true);

      public final boolean showInSidebar;
      public final boolean isHudCategory;

      ModuleCategory(boolean showInSidebar, boolean isHudCategory) {
         this.showInSidebar = showInSidebar;
         this.isHudCategory = isHudCategory;
      }
   }
}
