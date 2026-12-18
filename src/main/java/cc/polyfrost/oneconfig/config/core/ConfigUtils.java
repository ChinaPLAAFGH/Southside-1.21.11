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

package cc.polyfrost.oneconfig.config.core;

import cc.polyfrost.oneconfig.config.core.exceptions.InvalidTypeException;
import cc.polyfrost.oneconfig.config.elements.BasicOption;
import cc.polyfrost.oneconfig.config.elements.OptionCategory;
import cc.polyfrost.oneconfig.config.elements.OptionPage;
import cc.polyfrost.oneconfig.config.elements.OptionSubcategory;
import cc.polyfrost.oneconfig.config.options.Option;
import cc.polyfrost.oneconfig.config.options.impl.Button;
import cc.polyfrost.oneconfig.config.options.impl.Checkbox;
import cc.polyfrost.oneconfig.config.options.impl.Color;
import cc.polyfrost.oneconfig.config.options.impl.Dropdown;
import cc.polyfrost.oneconfig.config.options.impl.DualOption;
import cc.polyfrost.oneconfig.config.options.impl.Header;
import cc.polyfrost.oneconfig.config.options.impl.Info;
import cc.polyfrost.oneconfig.config.options.impl.KeyBind;
import cc.polyfrost.oneconfig.config.options.impl.Number;
import cc.polyfrost.oneconfig.config.options.impl.Slider;
import cc.polyfrost.oneconfig.config.options.impl.Switch;
import cc.polyfrost.oneconfig.config.options.impl.Text;
import cc.polyfrost.oneconfig.gui.elements.config.ConfigButton;
import cc.polyfrost.oneconfig.gui.elements.config.ConfigCheckbox;
import cc.polyfrost.oneconfig.gui.elements.config.ConfigColorElement;
import cc.polyfrost.oneconfig.gui.elements.config.ConfigDropdown;
import cc.polyfrost.oneconfig.gui.elements.config.ConfigDualOption;
import cc.polyfrost.oneconfig.gui.elements.config.ConfigHeader;
import cc.polyfrost.oneconfig.gui.elements.config.ConfigInfo;
import cc.polyfrost.oneconfig.gui.elements.config.ConfigKeyBind;
import cc.polyfrost.oneconfig.gui.elements.config.ConfigNumber;
import cc.polyfrost.oneconfig.gui.elements.config.ConfigSlider;
import cc.polyfrost.oneconfig.gui.elements.config.ConfigSwitch;
import cc.polyfrost.oneconfig.gui.elements.config.ConfigTextBox;
import cc.polyfrost.oneconfig.internal.config.profiles.Profiles;
import com.google.gson.FieldAttributes;
import java.io.File;
import java.lang.annotation.Annotation;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;

public class ConfigUtils {
   private static final Field OPTION_VALUE_FIELD = resolveOptionValueField();

   private static Field resolveOptionValueField() {
      try {
         return Option.class.getField("value");
      } catch (NoSuchFieldException exception) {
         throw new ExceptionInInitializerError(exception);
      }
   }

   public static File getProfileFile(String profileName) {
      return Profiles.getProfileFile(profileName);
   }

   public static BasicOption addOptionToPage2(OptionPage page, Option<?> setting) {
      BasicOption option = getOption2(setting);
      if (option == null) {
         return null;
      } else {
         getSubCategory(page, option.category, option.subcategory).options.add(option);
         return option;
      }
   }

   public static ArrayList<Field> getClassFields(Class<?> type) {
      ArrayList<Field> fields = new ArrayList<>(Arrays.asList(type.getDeclaredFields()));
      for (Class<?> parent = type.getSuperclass(); parent != null; parent = parent.getSuperclass()) {
         fields.addAll(Arrays.asList(parent.getDeclaredFields()));
      }
      return fields;
   }

   public static <T extends Annotation> T findAnnotation(FieldAttributes fieldAttributes, Class<T> annotationType) {
      T directAnnotation = fieldAttributes.getAnnotation(annotationType);
      if (directAnnotation != null) {
         return directAnnotation;
      } else {
         for (Annotation fieldAnnotation : fieldAttributes.getAnnotations()) {
            if (fieldAnnotation.annotationType().isAnnotationPresent(annotationType)) {
               return fieldAnnotation.annotationType().getAnnotation(annotationType);
            }
         }

         return null;
      }
   }

   public static <T extends Annotation> T findAnnotation(Method method, Class<T> annotationType) {
      if (method.isAnnotationPresent(annotationType)) {
         return method.getAnnotation(annotationType);
      } else {
         for (Annotation declaredAnnotation : method.getDeclaredAnnotations()) {
            if (declaredAnnotation.annotationType().isAnnotationPresent(annotationType)) {
               return declaredAnnotation.annotationType().getAnnotation(annotationType);
            }
         }

         return null;
      }
   }

   public static BasicOption getOption2(Option<?> setting) {
      return getOption2(setting, setting.category(), setting.subcategory());
   }

   public static void setField(Field field, Object value, Object receiver) {
      try {
         field.setAccessible(true);
         field.set(receiver, value);
      } catch (Exception exception) {
      }
   }

   public static void check(String annotationName, Field field, Class<?>... allowedTypes) {

      for (Class<?> allowedType : allowedTypes) {
         if (allowedType.isAssignableFrom(field.getType())) {
            return;
         }
      }

      String fieldName = field.getName();
      String declaringClassName = field.getDeclaringClass().getName();
      String expectedTypes = Arrays.toString(allowedTypes);
      String actualType = String.valueOf(field.getType());
      throw new InvalidTypeException(
         "Field " + fieldName + " in config " + declaringClassName + " is annotated as a " + annotationName + ", but is not of valid type, expected " + expectedTypes + " (found " + actualType + ")"
      );
   }

   public static Object getField(Field field, Object receiver) {
      try {
         field.setAccessible(true);
         return field.get(receiver);
      } catch (Exception exception) {
         return null;
      }
   }

   public static ArrayList<BasicOption> getClassOptions(Object instance) {
      ArrayList<BasicOption> options = new ArrayList<>();
      for (Field field : getClassFields(instance.getClass())) {
         Object receiver = Modifier.isStatic(field.getModifiers()) ? null : instance;
         if (field.canAccess(receiver)) {
            try {
               if (field.get(receiver) instanceof Option<?> setting) {
                  options.add(getOption2(setting));
               }
            } catch (IllegalAccessException ignored) {
            }
         }
      }
      return options;
   }

   public static BasicOption getOption2(Option<?> setting, String categoryName, String groupName) {
      Field valueField = OPTION_VALUE_FIELD;
      switch (setting.type()) {
         case SWITCH:
            Switch booleanSetting = (Switch)setting;
            return new ConfigSwitch(valueField, setting, booleanSetting.getLabel(), booleanSetting.getDescription(), categoryName, groupName, booleanSetting.getSize());
         case CHECKBOX:
            Checkbox checkbox = (Checkbox)setting;
            return new ConfigCheckbox(valueField, setting, checkbox.getLabel(), checkbox.getDescription(), categoryName, groupName, checkbox.getSize());
         case INFO:
            Info info = (Info)setting;
            return new ConfigInfo(valueField, setting, (String)info.getDefaultValue(), categoryName, groupName, info.getSize(), info.getType());
         case HEADER:
            Header header = (Header)setting;
            return new ConfigHeader(valueField, setting, header.getValue(), categoryName, groupName, header.getSize());
         case COLOR:
            Color colorSetting = (Color)setting;
            return new ConfigColorElement(
               valueField, setting, colorSetting.getLabel(), colorSetting.getDescription(), categoryName, groupName, colorSetting.getSize(), colorSetting.isAllowAlpha()
            );
         case DROPDOWN:
            Dropdown modeSetting = (Dropdown)setting;
            return new ConfigDropdown(valueField, setting, modeSetting.getLabel(), modeSetting.getDescription(), categoryName, groupName, modeSetting.getSize(), modeSetting.getOptions());
         case TEXT:
            Text textSetting = (Text)setting;
            String name = textSetting.getLabel();
            String description = textSetting.getDescription();
            int layoutColumn = textSetting.isSecure() || textSetting.isMultiline() ? 2 : textSetting.getSize();
            String placeholder = textSetting.getPlaceholder();
            boolean multiline = textSetting.isMultiline();
            boolean password = textSetting.isSecure();
            return new ConfigTextBox(valueField, setting, name, description, categoryName, groupName, layoutColumn, placeholder, password, multiline);
         case BUTTON:
            Button button = (Button)setting;
            return new ConfigButton(
               button.getValue(), setting, button.getLabel(), button.getDescription(), categoryName, groupName, button.getSize(), button.getText()
            );
         case SLIDER:
            Slider numberSetting = (Slider)setting;
            return new ConfigSlider(
               valueField,
               setting,
               numberSetting.getLabel(),
               numberSetting.getDescription(),
               categoryName,
               groupName,
               numberSetting.getMin(),
               numberSetting.getMax(),
               numberSetting.getStep(),
               numberSetting.isInstant(),
               numberSetting.getIncrement()
            );
         case NUMBER:
            Number number = (Number)setting;
            return new ConfigNumber(
               valueField, setting, number.getLabel(), number.getDescription(), categoryName, groupName, number.getMin(), number.getMax(), number.getStep(), number.getSize()
            );
         case KEYBIND:
            KeyBind keyBind = (KeyBind)setting;
            return new ConfigKeyBind(valueField, setting, keyBind.getLabel(), keyBind.getDescription(), categoryName, groupName, keyBind.getSize());
         case DUAL_OPTION:
            DualOption dualOption = (DualOption)setting;
            return new ConfigDualOption(
               valueField,
               setting,
               dualOption.getLabel(),
               dualOption.getDescription(),
               categoryName,
               groupName,
               dualOption.getSize(),
               dualOption.getLeft(),
               dualOption.getRight()
            );
         default:
            return null;
      }
   }

   public static <T extends Annotation> T findAnnotation(Class<?> type, Class<T> annotationType) {
      if (type.isAnnotationPresent(annotationType)) {
         return type.getAnnotation(annotationType);
      } else {
         for (Annotation declaredAnnotation : type.getDeclaredAnnotations()) {
            if (declaredAnnotation.annotationType().isAnnotationPresent(annotationType)) {
               return declaredAnnotation.annotationType().getAnnotation(annotationType);
            }
         }

         return null;
      }
   }

   public static File getProfileDir() {
      return Profiles.getProfileDir();
   }

   public static OptionSubcategory getSubCategory(OptionPage page, String categoryName, String subcategoryName) {
      if (!page.categories.containsKey(categoryName)) {
         page.categories.put(categoryName, new OptionCategory());
      }

      OptionCategory category = page.categories.get(categoryName);
      OptionSubcategory subcategory = category.subcategories.stream()
         .filter(candidate -> candidate.getName().equals(subcategoryName))
         .findFirst().orElse(null);
      if (category.subcategories.isEmpty() || subcategory == null) {
         subcategory = new OptionSubcategory(subcategoryName, categoryName);
         category.subcategories.add(subcategory);
      }

      return subcategory;
   }

   public static <T extends Annotation> T findAnnotation(Field field, Class<T> annotationType) {
      if (field.isAnnotationPresent(annotationType)) {
         return field.getAnnotation(annotationType);
      } else {
         for (Annotation declaredAnnotation : field.getDeclaredAnnotations()) {
            if (declaredAnnotation.annotationType().isAnnotationPresent(annotationType)) {
               return declaredAnnotation.annotationType().getAnnotation(annotationType);
            }
         }

         return null;
      }
   }

   public static String getCurrentProfile() {
      return Profiles.getCurrentProfile();
   }

}
