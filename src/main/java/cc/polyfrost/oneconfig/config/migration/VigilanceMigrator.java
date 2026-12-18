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

import cc.polyfrost.oneconfig.config.core.OneColor;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jetbrains.annotations.NotNull;

public class VigilanceMigrator implements Migrator {
   private static final Pattern categoryPattern = Pattern.compile("\\[\"?(?<category>[^.\\[\\]\"]+)\"?(\\.\"?(?<subcategory>[^.\\[\\]\"]+)\"?)?]");
   private static final Pattern booleanPattern = Pattern.compile("\"?(?<name>[^\\s\"]+)\"? = (?<value>true|false)");
   private static final Pattern numberPattern = Pattern.compile("\"?(?<name>[^\\s\"]+)\"? = (?<value>[\\d.]+)");
   private static final Pattern stringPattern = Pattern.compile("\"?(?<name>[^\\s\"]+)\"? = \"(?<value>.+)\"");
   private static final Pattern colorPattern = Pattern.compile("\"?(?<name>[^\\s\"]+)\"? = \"(?<value>(\\d{1,3},){3}\\d{1,3})\"");
   protected final String filePath;
   protected HashMap<String, HashMap<String, HashMap<String, Object>>> values = null;
   protected final boolean fileExists;

   public VigilanceMigrator(String filePath) {
      this.filePath = filePath;
      this.fileExists = new File(filePath).exists();
   }

   @NotNull
   protected String parse(@NotNull String key) {
      return key.toLowerCase().replace(" ", "_");
   }

   protected void generateValues() {
      if (this.values == null) {
         this.values = new HashMap<>();
      }

      try (BufferedReader bufferedReader = new BufferedReader(new FileReader(this.filePath))) {
         String category = null;
         String subcategory = null;

         String line;
         while ((line = bufferedReader.readLine()) != null) {
            Matcher sectionMatcher = categoryPattern.matcher(line);
            if (sectionMatcher.find()) {
               category = sectionMatcher.group("category");
               subcategory = sectionMatcher.group("subcategory");
               if (!this.values.containsKey(category)) {
                  this.values.put(category, new HashMap<>());
               }

               if (!this.values.get(category).containsKey(subcategory)) {
                  this.values.get(category).put(subcategory, new HashMap<>());
               }
            } else if (category != null) {
               HashMap<String, Object> sectionValues = this.values.get(category).get(subcategory);
               Matcher booleanMatcher = booleanPattern.matcher(line);
               if (booleanMatcher.find()) {
                  sectionValues.put(booleanMatcher.group("name"), Boolean.parseBoolean(booleanMatcher.group("value")));
               } else {
                  Matcher numberMatcher = numberPattern.matcher(line);
                  if (numberMatcher.find()) {
                     String numberText = numberMatcher.group("value");
                     if (numberText.contains(".")) {
                        sectionValues.put(numberMatcher.group("name"), Float.parseFloat(numberText));
                     } else {
                        sectionValues.put(numberMatcher.group("name"), Integer.parseInt(numberText));
                     }
                  } else {
                     Matcher colorMatcher = colorPattern.matcher(line);
                     if (colorMatcher.find()) {
                        String[] channelTexts = colorMatcher.group("value").split(",");
                        int[] channels = new int[4];

                        for (int channelIndex = 0; channelIndex < 4; channelIndex++) {
                           channels[channelIndex] = Integer.parseInt(channelTexts[channelIndex]);
                        }

                        sectionValues.put(colorMatcher.group("name"), new OneColor(channels[0], channels[1], channels[2], channels[3]));
                     }

                     Matcher stringMatcher = stringPattern.matcher(line);
                     if (stringMatcher.find()) {
                        sectionValues.put(stringMatcher.group("name"), stringMatcher.group("value"));
                     }
                  }
               }
            }
         }
      } catch (Exception exception) {
         exception.printStackTrace();
      }
   }

   @Override
   public Object getValue(Field field, @NotNull String name, @NotNull String category, String subcategory) {
      if (!this.fileExists) {
         return null;
      } else {
         if (this.values == null) {
            this.generateValues();
         }

         if (field.isAnnotationPresent(VigilanceName.class)) {
            VigilanceName migrationName = field.getAnnotation(VigilanceName.class);
            name = migrationName.name();
            category = migrationName.category();
            subcategory = migrationName.subcategory();
         }

         name = this.parse(name);
         category = this.parse(category);
         subcategory = this.parse(subcategory);
         return this.values.getOrDefault(category, new HashMap<>()).getOrDefault(subcategory, new HashMap<>()).getOrDefault(name, null);
      }
   }
}
