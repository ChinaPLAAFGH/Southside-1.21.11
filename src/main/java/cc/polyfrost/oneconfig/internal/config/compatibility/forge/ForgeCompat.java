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

package cc.polyfrost.oneconfig.internal.config.compatibility.forge;

import cc.polyfrost.oneconfig.config.Config;
import cc.polyfrost.oneconfig.config.data.Mod;
import com.google.gson.JsonObject;
import dev.southside.module.Category;
import java.util.HashMap;
import org.jetbrains.annotations.Nullable;

public class ForgeCompat {
   public static final HashMap<Mod, Runnable> compatMods = new HashMap<>();

   public static class ActionConfig extends Config {
      @Override
      public boolean supportsProfiles() {
         return false;
      }

      @Override
      public void openGui() {
         ForgeCompat.compatMods.get(this.mod).run();
      }

      @Override
      public void initialize() {
      }

      @Override
      public JsonObject save() {
         return new JsonObject();
      }

      ActionConfig(Mod descriptor) {
         super(descriptor, true, false);
      }

      @Override
      public void load(JsonObject jsonObject) {
      }
   }

   public static class ForgeCompatMod extends Mod {
      public ForgeCompatMod(String name, Category category, @Nullable String iconPath) {
         super(name, category, iconPath);
         this.config = new ActionConfig(this);
      }

      public ForgeCompatMod(String name, Category category) {
         this(name, category, null);
      }
   }
}
