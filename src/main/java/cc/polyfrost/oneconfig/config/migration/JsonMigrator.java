/*
 * This file is part of OneConfig.
 * OneConfig - Next Generation Config Library for Minecraft: Java Edition
 * Copyright (C) 2021~2023 Polyfrost.
 *   <https://polyfrost.cc> <https://github.com/Polyfrost/>
 *
 * DO NOT ALTER OR REMOVE COPYRIGHT NOTICES OR THIS FILE HEADER.
 *
 *   OneConfig is licensed under the terms of version 3 of the GNU Lesser
 * General Public License as published by the Free Software Foundation, AND
 * under the Additional Terms Applicable to OneConfig, as published by Polyfrost,
 * either version 1.0 of the Additional Terms, or (at your option) any later
 * version.
 *
 *   This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * Lesser General Public License for more details.
 *
 *   You should have received a copy of the GNU Lesser General Public
 * License.  If not, see <https://www.gnu.org/licenses/>. You should
 * have also received a copy of the Additional Terms Applicable
 * to OneConfig, as published by Polyfrost. If not, see
 * <https://polyfrost.cc/legal/oneconfig/additional-terms>
 */

package cc.polyfrost.oneconfig.config.migration;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import java.io.File;
import java.io.FileReader;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map.Entry;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class JsonMigrator implements Migrator {
   protected JsonObject object;
   protected HashMap<String, Object> values = null;

   private Object cast(JsonPrimitive primitive) {
      if (primitive.isJsonNull()) {
         return null;
      } else if (primitive.isBoolean()) {
         return primitive.getAsBoolean();
      } else if (primitive.isNumber()) {
         Number number = primitive.getAsNumber();
         if (number.floatValue() % 1.0F != 0.0F) {
            return number.floatValue();
         } else {
            return number.intValue();
         }
      } else {
         return primitive.getAsString();
      }
   }

   @Override
   public Object getValue(Field field, @Nullable String unusedName, @Nullable String unusedCategory, String unusedSubcategory) {
      if (this.object == null) {
         return null;
      } else {
         if (this.values == null) {
            this.generateValues();
         }

         String path;
         if (field.isAnnotationPresent(JsonName.class)) {
            JsonName migrationName = field.getAnnotation(JsonName.class);
            path = migrationName.value();
         } else {
            path = field.getName();
         }

         return this.values.get(this.parse(path));
      }
   }

   protected void generateValues() {
      if (this.object != null) {
         this.values = new HashMap<>();

         for (Entry<String, JsonElement> rootEntry : this.object.entrySet()) {
            this.loopThroughChildren(rootEntry.getKey(), rootEntry.getValue().getAsJsonObject());
         }
      }
   }

   protected String parse(@NotNull String path) {
      if (path.startsWith("/") || path.startsWith(".")) {
         path = path.substring(1);
      }

      return path.replace('/', '.');
   }

   protected void put(String path, JsonElement value) {
      if (value.isJsonNull()) {
         this.values.put(path, null);
      } else if (value.isJsonPrimitive()) {
         this.values.put(path, this.cast(value.getAsJsonPrimitive()));
      } else if (value.isJsonArray()) {
         JsonArray array = value.getAsJsonArray();
         Object[] values = new Object[array.size()];
         for (int index = 0; index < array.size(); index++) {
            values[index] = this.cast(array.get(index).getAsJsonPrimitive());
         }

         this.values.put(path, values);
      } else {
         this.values.put(path, value);
      }
   }

   public JsonMigrator(String filePath) {
      File file = new File(filePath);

      try (FileReader reader = new FileReader(file)) {
         this.object = JsonParser.parseReader(reader).getAsJsonObject();
      } catch (Exception exception) {
         exception.printStackTrace();
         this.object = null;
      }
   }

   protected void loopThroughChildren(String parentPath, JsonObject object) {
      for (Entry<String, JsonElement> property : object.entrySet()) {
         String path = parentPath + "." + property.getKey();
         if (property.getValue().isJsonObject()) {
            this.loopThroughChildren(path, property.getValue().getAsJsonObject());
         } else {
            this.put(path, property.getValue());
         }
      }
   }
}
