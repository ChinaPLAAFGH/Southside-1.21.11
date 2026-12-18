package dev.southside.module.impl.combat;

import dev.southside.module.Category;
import dev.southside.module.Module;
import net.minecraft.world.phys.AABB;
import cc.polyfrost.oneconfig.config.options.impl.Slider;

public class HitBox extends Module {
   public Slider horizontalExpansion = new Slider("XZExpand", 1.0, 0.0, 5.0, 0.01);
   public Slider verticalExpansion = new Slider("YExpand", 0.0, 0.0, 5.0, 0.01);

   public HitBox() {
      super(Category.Combat, "HitBox", "HitBox");
   }

   public AABB expandBoundingBox(AABB bounds) {
      double horizontal = this.horizontalExpansion.getValue().floatValue() / 2.0F;
      double vertical = this.verticalExpansion.getValue().floatValue() / 2.0F;
      return new AABB(
         bounds.minX - horizontal, bounds.minY - vertical, bounds.minZ - horizontal,
         bounds.maxX + horizontal, bounds.maxY + vertical, bounds.maxZ + horizontal
      );
   }
}
