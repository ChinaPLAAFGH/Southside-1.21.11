package cc.polyfrost.oneconfig.config.options.impl;

import cc.polyfrost.oneconfig.config.options.Option;
import cc.polyfrost.oneconfig.config.data.OptionType;

import org.jetbrains.annotations.NotNull;

public class Slider extends Option<java.lang.Number> {
   private final float min;
   private final float max;
   private final int step;
   private final String description;
   private final boolean instant;
   private final float increment;

   public Slider(String name, java.lang.Number value, java.lang.Number min, java.lang.Number max, java.lang.Number step) {
      this(name, min.floatValue(), max.floatValue(), "", false, step.floatValue(), value);
   }


   public String getDescription() {
      return this.description;
   }

   public double asDouble() {
      return this.getValue().doubleValue();
   }

   public double getDouble() {
      return this.getValue().doubleValue();
   }

   public boolean isInstant() {
      return this.instant;
   }

   public float getIncrement() {
      return this.increment;
   }

   @Override
   public OptionType type() {
      return OptionType.SLIDER;
   }

   public float getMax() {
      return this.max;
   }

   public float getMin() {
      return this.min;
   }

   public int getStep() {
      return this.step;
   }

   public Slider(String name, float min, float max, String description, boolean instant, java.lang.Number value) {
      this(name, min, max, description, instant, 0.1F, value);
   }

   public Slider(@NotNull String name, float min, float max, String description, boolean instant, float increment, java.lang.Number value) {
      super(name, value);
      this.min = min;
      this.max = max;
      this.step = 0;
      this.description = description;
      this.instant = instant;
      this.increment = increment;
   }

   public Slider(String name, int value, int min, int max, int step) {
      this(name, value, min, max, (double)step);
   }

   public Slider(String name, java.lang.Number value, java.lang.Number min, java.lang.Number max) {
      this(name, min.floatValue(), max.floatValue(), "", false, 0.1F, value);
   }
}
