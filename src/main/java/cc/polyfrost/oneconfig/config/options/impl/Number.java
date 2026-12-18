package cc.polyfrost.oneconfig.config.options.impl;

import cc.polyfrost.oneconfig.config.data.OptionType;
import cc.polyfrost.oneconfig.config.options.Option;

import org.jetbrains.annotations.NotNull;

public class Number extends Option<java.lang.Number> {
   private final float min;
   private final float max;
   private final int size;
   private final int step;
   private final String description;

   public float getMax() {
      return this.max;
   }

   public int getSize() {
      return this.size;
   }

   public float getMin() {
      return this.min;
   }

   public int getStep() {
      return this.step;
   }

   public String getDescription() {
      return this.description;
   }

   @Override
   public OptionType type() {
      return OptionType.NUMBER;
   }

   public Number(@NotNull String label, float min, float max, String description, java.lang.Number defaultValue) {
      super(label, defaultValue);
      this.min = min;
      this.max = max;
      this.step = 0;
      this.size = 2;
      this.description = description;
   }
}
