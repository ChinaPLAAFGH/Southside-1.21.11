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

package cc.polyfrost.oneconfig.config;

import cc.polyfrost.oneconfig.config.core.ConfigUtils;
import cc.polyfrost.oneconfig.config.core.OneColor;
import cc.polyfrost.oneconfig.config.core.OneKeyBind;
import cc.polyfrost.oneconfig.config.data.Mod;
import cc.polyfrost.oneconfig.config.data.PageLocation;
import cc.polyfrost.oneconfig.config.elements.BasicOption;
import cc.polyfrost.oneconfig.config.elements.OptionPage;
import cc.polyfrost.oneconfig.config.elements.OptionSubcategory;
import cc.polyfrost.oneconfig.config.options.Option;
import cc.polyfrost.oneconfig.config.options.WrappedValue;
import cc.polyfrost.oneconfig.config.options.impl.HUD;
import cc.polyfrost.oneconfig.config.options.impl.Page;
import cc.polyfrost.oneconfig.gui.OneConfigGui;
import cc.polyfrost.oneconfig.gui.elements.config.ConfigHeader;
import cc.polyfrost.oneconfig.gui.elements.config.ConfigKeyBind;
import cc.polyfrost.oneconfig.gui.elements.config.ConfigPageButton;
import cc.polyfrost.oneconfig.gui.pages.ModConfigPage;
import cc.polyfrost.oneconfig.hud.BasicHud;
import cc.polyfrost.oneconfig.hud.Position;
import cc.polyfrost.oneconfig.internal.config.core.ConfigCore;
import cc.polyfrost.oneconfig.internal.config.core.KeyBindHandler;
import cc.polyfrost.oneconfig.internal.hud.HudCore;
import cc.polyfrost.oneconfig.libs.universal.UResolution;
import cc.polyfrost.oneconfig.utils.gui.GuiUtils;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import dev.southside.Southside;
import dev.southside.module.Module;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.Contract;

public class Config {
   public final transient HashMap<String, BasicOption> optionNames = new HashMap<>();
   public final transient Gson gson = this.addGsonOptions(new GsonBuilder()).create();
   public final transient List<Consumer<Boolean>> toggleListener = new ArrayList<>();
   public final transient Mod mod;
   public WrappedValue<Boolean> enabled = new WrappedValue<>("Enabled", false) {
      @Override
      public void setValue(Boolean enabled) {
         super.setValue(enabled);
         toggleListener.forEach(listener -> listener.accept(enabled));
      }
   };
   public final boolean canToggle;
   public final transient Logger logger;

   public Config(Mod mod, boolean initiallyEnabled, boolean canToggle) {
      this.mod = mod;
      this.enabled.setValue(initiallyEnabled);
      this.canToggle = canToggle;
      this.logger = LogManager.getLogger(this.getClass());
   }

   public Config(Mod mod, boolean initiallyEnabled) {
      this(mod, initiallyEnabled, true);
   }

   public Config(Mod mod) {
      this(mod, false);
   }

   public void initialize() {
      ConfigCore.mods.add(this.mod);
   }

   public void setEnable(boolean enabled) {
      this.enabled.setValue(enabled);
   }

   public boolean isEnabled() {
      return this.enabled.getValue();
   }

   public void registerToggleListener(Consumer<Boolean> listener) {
      this.toggleListener.add(listener);
   }

   public void reInitialize() {
      this.logger.trace("Reinitializing config for {}...", this.mod.name);
      if (this instanceof Module module) {
         try {
            Southside.INSTANCE.getModuleManager().getConfigStore().reload(module);
         } catch (IOException ioException) {
            this.logger.error("Cannot reload {}", this.mod.name, ioException);
         }
      } else {
         this.initialize();
      }
   }

   public void reset() {

      try {
         parseConfig(null, this);
      } catch (Exception exception) {
         exception.printStackTrace();
      }
   }

   public JsonObject save() {
      this.logger.trace("Saving config for {}...", this.mod.name);
      try {
         return saveConfig(new JsonObject(), this);
      } catch (Exception exception) {
         throw new IllegalStateException("Cannot serialize " + this.mod.name, exception);
      }
   }

   public void load(JsonObject root) {
      this.logger.trace("Loading config for {}...", this.mod.name);

      try {
         JsonObject moduleObject = root.getAsJsonObject(this.mod.name);
         parseConfig(moduleObject, this);
      } catch (Exception exception) {
         throw new IllegalArgumentException("Invalid settings for " + this.mod.name + ": " + exception.getMessage(), exception);
      }
   }

   private static List<Field> collectConfigFields(Class<?> type) {
      // Public fields also appear in getDeclaredFields; preserve their first position.
      LinkedHashSet<Field> fields = new LinkedHashSet<>(Arrays.asList(type.getFields()));
      fields.addAll(Arrays.asList(type.getDeclaredFields()));
      return new ArrayList<>(fields);
   }

   public static void parseConfig(JsonObject input, Object instance) throws Exception {
      List<Field> fields = collectConfigFields(instance.getClass());

      for (Field field : fields) {
         boolean wrappedInput = false;
         Object entryValue;
         if (!(instance instanceof WrappedValue) && !(instance instanceof Option)) {
            boolean staticField = Modifier.isStatic(field.getModifiers());
            Object receiver = staticField ? null : instance;

            if (!field.canAccess(receiver) || Modifier.isTransient(field.getModifiers())) {
               field.setAccessible(true);
            }


            entryValue = field.get(receiver);
         } else {
            entryValue = instance;
            wrappedInput = true;
         }

         if (entryValue instanceof WrappedValue configValue) {
            String configName = configValue.getLabel();
            Class valueType = configValue.getTargetClass();
            if (input == null) {
               if (configName.equals("Enabled") && instance instanceof Module module) {
                  module.setEnabled((Boolean)configValue.getDefaultValue());
                  continue;
               }

               configValue.reset();
               if (wrappedInput) {
                  break;
               }
               continue;
            }

            JsonElement configElement = input.get(configName);
            if (configElement != null) {
               if (valueType.isAssignableFrom(Boolean.class)) {
                  if (configName.equals("Enabled") && instance instanceof Module module2) {
                     module2.setEnabled(configElement.getAsBoolean());
                  } else {
                     Boolean booleanValue = configElement.getAsBoolean();
                     configValue.setValue(booleanValue);
                  }
               } else if (valueType.isAssignableFrom(Character.class)) {
                  Character characterValue = configElement.getAsCharacter();
                  configValue.setValue(characterValue);
               } else if (valueType.isAssignableFrom(Short.class)) {
                  Short shortValue = configElement.getAsShort();
                  configValue.setValue(shortValue);
               } else if (valueType.isAssignableFrom(Byte.class)) {
                  Byte byteValue = configElement.getAsByte();
                  configValue.setValue(byteValue);
               } else if (valueType.isAssignableFrom(Integer.class)) {
                  Integer integerValue = configElement.getAsInt();
                  configValue.setValue(integerValue);
               } else if (valueType.isAssignableFrom(Float.class)) {
                  Float floatValue = configElement.getAsFloat();
                  configValue.setValue(floatValue);
               } else if (valueType.isAssignableFrom(Long.class)) {
                  Long longValue = configElement.getAsLong();
                  configValue.setValue(longValue);
               } else if (valueType.isAssignableFrom(Double.class)) {
                  Double doubleValue = configElement.getAsDouble();
                  configValue.setValue(doubleValue);
               } else if (valueType.isAssignableFrom(String.class)) {
                  configValue.setValue(configElement.getAsString());
               } else if (valueType.isAssignableFrom(Position.class)) {
                  JsonObject positionObject = configElement.getAsJsonObject();
                  Position position = (Position)configValue.getValue();
                  float offsetX = positionObject.get("x").getAsFloat();
                  float offsetY = positionObject.get("y").getAsFloat();
                  position = new Position(position.getHud(), offsetX, offsetY, (float)UResolution.getScaledWidth(), (float)UResolution.getScaledHeight());
                  int anchorIndex = Integer.parseInt(positionObject.get("anchor").getAsString());
                  position.anchor = Position.AnchorPosition.values()[anchorIndex];
                  configValue.setValue(position);
               }
            }
         } else if (entryValue instanceof Option setting) {
            String settingName = setting.getLabel();
            if (input == null) {
               if (entryValue instanceof HUD) {
                  parseConfig(null, setting.getValue());
               } else if (entryValue instanceof Page) {
                  Object defaultNestedValue = setting.getValue();
                  if (!(defaultNestedValue instanceof cc.polyfrost.oneconfig.gui.pages.Page)) {
                     parseConfig(null, setting.getValue());
                  }
               } else {
                  setting.reset();
               }
               if (wrappedInput) {
                  break;
               }
               continue;
            }

            JsonElement settingElement = input.get(settingName);
            if (settingElement != null) {
               if (entryValue instanceof HUD) {
                  parseConfig(settingElement.getAsJsonObject(), setting.getValue());
               } else if (entryValue instanceof Page) {
                  Object nestedValue = setting.getValue();
                  if (!(nestedValue instanceof cc.polyfrost.oneconfig.gui.pages.Page)) {
                     parseConfig(settingElement.getAsJsonObject(), setting.getValue());
                  }
               } else {
                  switch (setting.type()) {
                     case SWITCH:
                     case CHECKBOX:
                     case DUAL_OPTION:
                        setting.setValue(settingElement.getAsBoolean());
                        break;
                     case TEXT:
                        setting.setValue(settingElement.getAsString());
                        break;
                     case SLIDER:
                     case NUMBER:
                        setting.setValue(settingElement.getAsNumber());
                        break;
                     case COLOR:
                        JsonObject colorObject = settingElement.getAsJsonObject();
                        JsonArray hsba = colorObject.get("hsba").getAsJsonArray();
                        JsonPrimitive chromaPeriod = colorObject.get("dataBit").getAsJsonPrimitive();
                        OneColor color = new OneColor(
                           hsba.get(0).getAsNumber().intValue(),
                           hsba.get(1).getAsNumber().intValue(),
                           hsba.get(2).getAsNumber().intValue(),
                           hsba.get(3).getAsNumber().intValue(),
                           chromaPeriod.getAsInt()
                        );
                        setting.setValue(color);
                        break;
                     case DROPDOWN:
                        setting.setValue(settingElement.getAsNumber().intValue());
                        break;
                     case KEYBIND:
                        Option keybindSetting = setting;
                        ((OneKeyBind)setting.value).keyBinds.clear();
                        JsonObject keybindObject = settingElement.getAsJsonObject();
                        JsonArray keyCodes = keybindObject.get("keyBinds").getAsJsonArray();
                        int[] keys = new int[keyCodes.size()];

                        for (int keyIndex = 0; keyIndex < keyCodes.size(); keyIndex++) {
                           keys[keyIndex] = keyCodes.get(keyIndex).getAsNumber().intValue();
                        }

                        for (int keyCode : keys) {
                           ((OneKeyBind)keybindSetting.value).keyBinds.add(keyCode);
                        }

                        if (keybindSetting.basicOption != null) {
                           keybindSetting.basicOption.triggerListeners();
                        }
                  }
               }
            }
         }

         if (wrappedInput) {
            break;
         }
      }
   }

   public static JsonObject saveConfig(JsonObject output, Object instance) throws Exception {
      List<Field> fields = collectConfigFields(instance.getClass());

      for (Field field : fields) {
         boolean wrappedInput = false;
         Object entryValue;
         if (!(instance instanceof WrappedValue) && !(instance instanceof Option)) {
            boolean staticField = Modifier.isStatic(field.getModifiers());
            if (Modifier.isTransient(field.getModifiers())) {
               continue;
            }

            Object receiver = staticField ? null : instance;

            if (!field.canAccess(receiver)) {
               field.setAccessible(true);
            }


            entryValue = field.get(receiver);
         } else {
            entryValue = instance;
            wrappedInput = true;
         }

         if (entryValue instanceof WrappedValue configValue) {
            String configName = configValue.getLabel();
            Class valueType = configValue.getTargetClass();
            Object storedValue = configValue.getValue();
            if (storedValue != null) {
               if (valueType.isAssignableFrom(Boolean.class)) {
                  output.addProperty(configName, (Boolean)storedValue);
               } else if (valueType.isAssignableFrom(Character.class)) {
                  output.addProperty(configName, (Character)storedValue);
               } else if (valueType.isAssignableFrom(Short.class)) {
                  output.addProperty(configName, (Short)storedValue);
               } else if (valueType.isAssignableFrom(Byte.class)) {
                  output.addProperty(configName, (Byte)storedValue);
               } else if (valueType.isAssignableFrom(Integer.class)) {
                  output.addProperty(configName, (Integer)storedValue);
               } else if (valueType.isAssignableFrom(Float.class)) {
                  output.addProperty(configName, (Float)storedValue);
               } else if (valueType.isAssignableFrom(Long.class)) {
                  output.addProperty(configName, (Long)storedValue);
               } else if (valueType.isAssignableFrom(Double.class)) {
                  output.addProperty(configName, (Double)storedValue);
               } else if (valueType.isAssignableFrom(String.class)) {
                  output.addProperty(configName, (String)storedValue);
               } else if (valueType.isAssignableFrom(Position.class)) {
                  Position position = (Position)storedValue;
                  JsonObject positionObject = new JsonObject();
                  positionObject.addProperty("anchor", String.valueOf(position.anchor.ordinal()));
                  positionObject.addProperty("x", position.x);
                  positionObject.addProperty("y", position.y);
                  output.add(configName, positionObject);
               }
            }
         } else if (entryValue instanceof Option setting) {
            String settingName = setting.getLabel();
            Object settingValue = setting.getValue();
            if (settingValue != null) {
               if (entryValue instanceof HUD) {
                  output.add(settingName, saveConfig(new JsonObject(), settingValue));
               } else if (entryValue instanceof Page) {
                  Object nestedValue = setting.getValue();
                  if (!(nestedValue instanceof cc.polyfrost.oneconfig.gui.pages.Page)) {
                     output.add(settingName, saveConfig(new JsonObject(), settingValue));
                  }
               } else {
                  switch (setting.type()) {
                     case SWITCH:
                     case CHECKBOX:
                     case DUAL_OPTION:
                        output.addProperty(settingName, (Boolean)settingValue);
                        break;
                     case TEXT:
                        output.addProperty(settingName, (String)settingValue);
                        break;
                     case SLIDER:
                     case NUMBER:
                        output.addProperty(settingName, (Number)settingValue);
                        break;
                     case COLOR:
                        OneColor color = (OneColor)settingValue;
                        JsonObject colorObject = new JsonObject();
                        JsonArray hsba = new JsonArray();

                        for (short channel : color.getHSBA()) {
                           hsba.add(channel);
                        }

                        colorObject.add("hsba", hsba);
                        colorObject.addProperty("dataBit", color.dataBit);
                        output.add(settingName, colorObject);
                        break;
                     case DROPDOWN:
                        output.addProperty(settingName, (Integer)settingValue);
                        break;
                     case KEYBIND:
                        OneKeyBind keybind = (OneKeyBind)settingValue;
                        JsonObject keybindObject = new JsonObject();
                        JsonArray keyCodes = new JsonArray();

                        for (Integer keyCode : keybind.keyBinds) {
                           keyCodes.add(keyCode);
                        }

                        keybindObject.add("keyBinds", keyCodes);
                        output.add(settingName, keybindObject);
                  }
               }
            }
         }

         if (wrappedInput) {
            break;
         }
      }

      return output;
   }

   public final ArrayList<BasicOption> generateOptionList(Object instance, OptionPage optionPage, Mod mod) {
      return this.generateOptionList(new ArrayList<>(), instance, instance.getClass(), optionPage, mod);
   }

   public final ArrayList<BasicOption> generateOptionList(
      ArrayList<BasicOption> options, Object instance, Class<?> type, OptionPage optionPage, Mod mod, Object... groupingOverride
   ) {
      this.logger.trace("Generating option list for {}... (targetting={})", mod.name, type.getName());
      Class<?> superclass = type.getSuperclass();
      if (superclass != Object.class) {
         options.addAll(this.generateOptionList(new ArrayList<>(), instance, superclass, optionPage, mod, groupingOverride));
      }

      for (Field field : type.getDeclaredFields()) {
         boolean staticField = Modifier.isStatic(field.getModifiers());
         Object receiver = staticField ? null : instance;

         if (!field.canAccess(receiver)) {
            field.setAccessible(true);
         }

         Object fieldValue;
         try {

            fieldValue = field.get(receiver);
         } catch (IllegalAccessException illegalAccessException) {
            illegalAccessException.printStackTrace();
            continue;
         }

         if (fieldValue instanceof Option setting) {
            if (fieldValue instanceof HUD hudSetting) {
               hudSetting.getValue().position.getValue().setHud(hudSetting.getValue());
               hudSetting.getValue().setConfig(this);
               HudCore.huds.put(hudSetting, hudSetting.getValue());
               ArrayList<BasicOption> hudOptions = new ArrayList<>();
               hudOptions.add(new ConfigHeader(null, null, hudSetting.getLabel(), hudSetting.category(), hudSetting.subcategory(), 2));
               hudOptions = this.generateOptionList(
                  hudOptions, hudSetting.getValue(), hudSetting.getValue().getClass(), optionPage, mod, hudSetting.category(), hudSetting.subcategory()
               );
               HudCore.hudOptions.addAll(hudOptions);
               if (hudSetting.getValue() instanceof BasicHud background) {

                  try {
                     if (background.paddingX.getValue().floatValue() > 10.0F) {
                        background.paddingX.setValue(5.0F);
                     }

                     if (background.paddingY.getValue().floatValue() > 10.0F) {
                        background.paddingY.setValue(5.0F);
                     }
                  } catch (Exception exception) {
                     exception.printStackTrace();
                  }
               }

               ConfigUtils.getSubCategory(optionPage, setting.category(), setting.subcategory()).options.addAll(hudOptions);
            } else if (fieldValue instanceof Page page) {
               OptionSubcategory subcategory = ConfigUtils.getSubCategory(optionPage, page.category(), page.subcategory());
               Object nestedValue = page.getValue();
               if (nestedValue != null) {
                  ConfigPageButton nestedEntry;
                  if (nestedValue instanceof cc.polyfrost.oneconfig.gui.pages.Page nestedPage) {
                     nestedEntry = new ConfigPageButton(field, instance, page.getLabel(), page.getDescription(), page.category(), page.subcategory(), nestedPage);
                  } else {
                     OptionPage nestedSettings = new OptionPage(page.getLabel(), mod);
                     this.generateOptionList(nestedValue, nestedSettings, mod);
                     nestedEntry = new ConfigPageButton(field, instance, page.getLabel(), page.getDescription(), page.category(), page.subcategory(), nestedSettings);
                  }

                  if (page.getLocation() == PageLocation.TOP) {
                     subcategory.topButtons.add(nestedEntry);
                  } else {
                     subcategory.bottomButtons.add(nestedEntry);
                  }
               }
            } else {
               BasicOption option;
               if (groupingOverride.length == 2) {
                  option = ConfigUtils.getOption2(setting, (String)groupingOverride[0], (String)groupingOverride[1]);
               } else {
                  option = ConfigUtils.addOptionToPage2(optionPage, setting);
               }

               this.optionNames.put(setting.getLabel(), option);
               options.add(option);
            }
         }
      }

      this.logger.trace("Finished generating option list for {} (targetting={})", mod.name, type.getName());
      return options;
   }

   public GsonBuilder addGsonOptions(GsonBuilder gsonBuilder) {
      return gsonBuilder.excludeFieldsWithModifiers(Modifier.TRANSIENT).setPrettyPrinting();
   }

   public void openGui() {
      if (this.mod != null) {
         GuiUtils.displayScreen(new OneConfigGui(new ModConfigPage(this.mod.defaultPage)));
      }
   }

   public final void addDependency(String optionName, String conditionName, Supplier<Boolean> condition) {
      if (this.optionNames.containsKey(optionName)) {
         BasicOption option = this.optionNames.get(optionName);
         option.addDependency(conditionName, condition);
      }
   }

   public final void addDependency(String optionName, Supplier<Boolean> condition) {
      if (this.optionNames.containsKey(optionName)) {
         this.optionNames.get(optionName).addDependency(condition);
      }
   }

   public final void addDependency(String optionName, String dependencyName) {
      if (this.optionNames.containsKey(optionName) && this.optionNames.containsKey(dependencyName)) {
         BasicOption dependency = this.optionNames.get(dependencyName);
         this.optionNames.get(optionName).addDependency(dependency.name, () -> {
            try {
               return (Boolean)dependency.get();
            } catch (IllegalAccessException ignored) {
               return true;
            }
         });
      }
   }

   @Deprecated
   public final void addDependency(String optionName, boolean conditionValue) {
      if (this.optionNames.containsKey(optionName)) {
         this.optionNames.get(optionName).addDependency(() -> conditionValue);
      }
   }

   public final void hideIf(String optionName, Supplier<Boolean> condition) {
      if (this.optionNames.containsKey(optionName)) {
         this.optionNames.get(optionName).addHideCondition(condition);
      }
   }

   public final void hideIf(String optionName, String dependencyName) {
      if (this.optionNames.containsKey(optionName) && this.optionNames.containsKey(dependencyName)) {
         this.optionNames.get(optionName).addHideCondition(() -> {
            try {
               return (Boolean)this.optionNames.get(dependencyName).get();
            } catch (IllegalAccessException ignored) {
               return true;
            }
         });
      }
   }

   @Deprecated
   public final void hideIf(String optionName, boolean conditionValue) {
      if (this.optionNames.containsKey(optionName)) {
         this.optionNames.get(optionName).addHideCondition(() -> conditionValue);
      }
   }

   public final void addListener(String optionName, Runnable listener) {
      if (this.optionNames.containsKey(optionName)) {
         this.optionNames.get(optionName).addListener(listener);
      }
   }

   public final void registerKeyBind(OneKeyBind keybind, Runnable action) {
      Field boundField = null;
      Object receiver = null;

      for (BasicOption option : this.optionNames.values()) {
         if (option instanceof ConfigKeyBind) {
            try {
               Field candidateField = option.getField();
               OneKeyBind candidateKeybind = (OneKeyBind)option.get();
               if (candidateKeybind == keybind) {
                  boundField = candidateField;
                  receiver = option.getParent();
                  break;
               }
            } catch (IllegalAccessException illegalAccessException) {
            }
         }
      }

      keybind.setRunnable(action);
      KeyBindHandler.INSTANCE.addKeyBind(boundField, receiver, keybind);
   }

   public boolean supportsProfiles() {
      return true;
   }

   @Experimental
   @Contract("null -> null")
   public static Mod register(Mod mod) {
      if (mod == null) {
         return null;
      } else if (ConfigCore.mods.contains(mod)) {
         return mod;
      } else {
         ConfigCore.mods.add(mod);
         ConfigCore.sortMods();
         return null;
      }
   }

   public final void preload() {
   }

}
