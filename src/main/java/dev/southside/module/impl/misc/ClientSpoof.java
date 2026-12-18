package dev.southside.module.impl.misc;

import dev.southside.module.Category;
import dev.southside.module.Module;
import cc.polyfrost.oneconfig.config.options.impl.Dropdown;

public class ClientSpoof extends Module {
   public Dropdown spoofMode = new Dropdown("Spoof Mode", "Forge", "Vanilla", "Forge");

   public String getClientBrand() {
      String currentValue = this.spoofMode.getCurrentValue();

      return switch (currentValue) {
         case "Vanilla" -> "vanilla";
         case "Forge" -> "forge";
         default -> "fabric";
      };
   }

   public ClientSpoof() {
      super(Category.Misc, "ClientSpoof", "Spoof your client");
   }
}
