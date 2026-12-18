package cc.polyfrost.oneconfig.config.options.impl;

import cc.polyfrost.oneconfig.config.data.OptionType;
import cc.polyfrost.oneconfig.config.options.Option;

import cc.polyfrost.oneconfig.config.core.OneColor;
import org.jetbrains.annotations.NotNull;

public class Color extends Option<OneColor> {
   private final String description;
   private final boolean allowAlpha;
   private final int size;

   public boolean isAllowAlpha() {
      return this.allowAlpha;
   }

   public Color(@NotNull String label, String description, boolean allowAlpha, OneColor defaultValue) {
      super(label, defaultValue);
      this.description = description;
      this.allowAlpha = allowAlpha;
      this.size = 1;
   }

   public Color(@NotNull String label, String description, @NotNull OneColor defaultValue) {
      this(label, description, true, defaultValue);
   }

   public String getDescription() {
      return this.description;
   }

   public Color(@NotNull String label, @NotNull OneColor defaultValue) {
      this(label, "", true, defaultValue);
   }

   public Color(@NotNull String label, boolean allowAlpha, @NotNull OneColor defaultValue) {
      this(label, "", allowAlpha, defaultValue);
   }

   @Override
   public OptionType type() {
      return OptionType.COLOR;
   }

   public int getSize() {
      return this.size;
   }
}
