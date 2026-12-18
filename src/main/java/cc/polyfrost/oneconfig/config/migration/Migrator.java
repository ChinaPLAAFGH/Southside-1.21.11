package cc.polyfrost.oneconfig.config.migration;

import java.lang.reflect.Field;
import org.jetbrains.annotations.Nullable;

public interface Migrator {
   @Nullable
   Object getValue(Field field, String name, String category, String subcategory);
}
