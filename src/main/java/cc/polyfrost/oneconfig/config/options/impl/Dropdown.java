package cc.polyfrost.oneconfig.config.options.impl;

import cc.polyfrost.oneconfig.config.options.Option;
import cc.polyfrost.oneconfig.config.data.OptionType;

import java.util.Arrays;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.NotNull;

public class Dropdown extends Option<Integer> {
   public final String[] options;
   private final String description;
   private final int size;

   public Dropdown(@NotNull String label, String[] options, String description, int size, @NotNull Integer defaultValue) {
      super(label, normalizeIndex(options, defaultValue));
      this.options = options;
      this.description = description;
      this.size = size;
   }

   public String getDescription() {
      return this.description;
   }

   public String[] getOptions() {
      return this.options;
   }

   public Dropdown(String label, String defaultOption, String... options) {
      this(label, options, "", 1, Arrays.asList(options).indexOf(defaultOption));
   }

   public String getCurrentValue() {
      return this.options[this.getValue()];
   }

   public String getMode() {
      return this.getCurrentValue();
   }

   public boolean isMode(String mode) {
      return this.getMode().equalsIgnoreCase(mode);
   }

   @Override
   public Integer getValue() {
      // Configuration fields can be assigned reflectively without using the setter.
      if (this.options != null) {
         this.value = normalizeIndex(this.options, this.value);
      }
      return this.value;
   }

   @Override
   public void setValue(Integer index) {
      if (this.options != null) {
         super.setValue(normalizeIndex(this.options, index));
      }
   }

   private static int normalizeIndex(String[] options, Integer index) {
      if (options == null || options.length == 0) {
         throw new IllegalArgumentException("A mode setting must have at least one option");
      }
      return Mth.clamp(index == null ? 0 : index, 0, options.length - 1);
   }

   @Override
   public OptionType type() {
      return OptionType.DROPDOWN;
   }

   public int getSize() {
      return this.size;
   }
}
