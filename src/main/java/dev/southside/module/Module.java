package dev.southside.module;

import cc.polyfrost.oneconfig.config.Config;
import cc.polyfrost.oneconfig.config.core.OneKeyBind;
import cc.polyfrost.oneconfig.config.data.Mod;
import cc.polyfrost.oneconfig.config.options.impl.KeyBind;
import cc.polyfrost.oneconfig.config.options.impl.Slider;
import com.google.gson.JsonObject;
import dev.southside.Southside;
import dev.southside.config.JsonSerializable;
import dev.southside.module.impl.client.ClientSettings;
import dev.southside.module.impl.client.Notification;
import dev.southside.utils.ChatLogger;
import dev.southside.utils.ClientSounds;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import org.jetbrains.annotations.NotNull;

public abstract class Module extends Config implements ChatLogger, JsonSerializable<Module>, Comparable<Module> {
   public KeyBind bind;
   public static Minecraft minecraftClient = Minecraft.getInstance();
   protected static final Minecraft mc = minecraftClient;
   public Runnable initPostRunnable;
   public boolean initialized = true;
   public RandomSource random = RandomSource.create();
   public Category category;
   public boolean enabledByDefault;
   public String name;
   public String description;
   public String infoText = "";
   public String nameKey;
   public boolean visible = true;

   public Module(Category category, String name, String description, int key, boolean enabledByDefault, boolean visible) {
      super(new Mod(name, category));
      this.category = category;
      this.name = name;
      this.description = description;
      this.nameKey = name;
      OneKeyBind keybind = new OneKeyBind(key);
      this.bind = new KeyBind("Bind", "", 1, keybind);
      this.enabledByDefault = enabledByDefault;
      this.visible = visible;
   }

   public Module(Category category, String name, String description, int key, boolean enabledByDefault) {
      this(category, name, description, key, enabledByDefault, true);
   }

   public Module(Category category, String name, String description, int key) {
      this(category, name, description, key, false, true);
   }

   public Module(Category category, String name, String description, boolean enabledByDefault) {
      this(category, name, description, -1, enabledByDefault, true);
   }

   public Module(Category category, String name, String description) {
      this(category, name, description, -1, false, true);
   }

   public Module(Category category, String name, int key, boolean enabledByDefault) {
      this(category, name, "NONE", key, enabledByDefault, true);
   }

   public Module(Category category, String name, int key) {
      this(category, name, "NONE", key, false, true);
   }

   public Module(Category category, String name, boolean enabledByDefault) {
      this(category, name, "NONE", -1, enabledByDefault, true);
   }

   public Module(Category category, String name) {
      this(category, name, "NONE", -1, false, true);
   }

   public Module(Category category, String name, boolean enabledByDefault, boolean visible) {
      this(category, name, "NONE", -1, enabledByDefault, visible);
   }

   @Override
   public void initialize() {
      super.initialize();
      this.registerKeyBind(this.bind.getValue(), this::toggleFromKeybind);
      this.bind.getDefaultValue().setRunnable(this.bind.getValue().getRunnable());
   }

   public void initPostRunnable() {
      if (this.initPostRunnable != null) {
         this.initPostRunnable.run();
      }
   }

   public void toggleFromKeybind() {
      if (minecraftClient.screen == null) {
         this.setEnabled(!this.enabled.getValue());
      }
   }

   public void toggle() {
      this.setEnabled(!this.enabled.getValue());
   }

   @Override
   public boolean isEnabled() {
      return super.isEnabled();
   }

   public void setEnabled(boolean enabled) {
      if (enabled == this.enabled.getValue()) {
         return;
      }
      float volume = ClientSettings.soundVolume.getValue().floatValue();
      this.showToggleNotification(enabled);
      this.playToggleSound(enabled, volume);
      this.enabled.setValue(enabled);
      if (enabled) {
         this.onEnable();
         if (this.enabled.getValue()) {
            Southside.INSTANCE.getEventBus().subscribe(this);
         }
      } else {
         Southside.INSTANCE.getEventBus().unsubscribe(this);
         this.onDisable();
      }
   }

   @Override
   public void setEnable(boolean enabled) {
      this.setEnabled(enabled);
   }

   private void showToggleNotification(boolean enabled) {
      String message = "Toggled " + this.nameKey + (enabled ? " on." : " off.");
      Notification.show("Module", message,
         enabled ? Notification.NotificationType.ENABLED : Notification.NotificationType.DISABLED);
   }

   private void playToggleSound(boolean enabled, float volume) {
      if (Minecraft.getInstance() == null || Minecraft.getInstance().player == null || Minecraft.getInstance().level == null) {
         return;
      }
      SoundEvent sound = switch (ClientSettings.soundStyle.getCurrentValue()) {
         case "Sigma" -> enabled ? ClientSounds.SIGMA_ENABLE : ClientSounds.SIGMA_DISABLE;
         case "Piano" -> enabled ? ClientSounds.PIANO_ENABLE : ClientSounds.PIANO_DISABLE;
         case "Default" -> enabled ? ClientSounds.DEFAULT_ENABLE : ClientSounds.DEFAULT_DISABLE;
         default -> null;
      };
      if (sound != null) {
         minecraftClient.level.playSound(minecraftClient.player, minecraftClient.player.blockPosition(), sound, SoundSource.BLOCKS, volume, 1.0F);
      }
   }

   public void onEnable() {
   }

   public void onDisable() {
   }

   public void linkMinMax(Slider minimum, Slider maximum) {
      this.addListener(minimum.getLabel(), () -> clampToMaximum(minimum, maximum));
      this.addListener(maximum.getLabel(), () -> clampToMinimum(maximum, minimum));
   }

   private static void clampToMaximum(Slider value, Slider maximum) {
      if (value.getValue().floatValue() > maximum.getValue().floatValue()) {
         value.setValue(maximum.getValue());
      }
   }

   private static void clampToMinimum(Slider value, Slider minimum) {
      if (value.getValue().floatValue() < minimum.getValue().floatValue()) {
         value.setValue(minimum.getValue());
      }
   }

   protected final void loadWithLegacyLabels(JsonObject root, Map<String, String> legacyLabels) {
      if (!root.has(mod.name) || !root.get(mod.name).isJsonObject()) {
         super.load(root);
         return;
      }
      JsonObject settings = root.getAsJsonObject(mod.name).deepCopy();
      legacyLabels.forEach((label, oldLabel) -> {
         if (!settings.has(label) && settings.has(oldLabel)) {
            settings.add(label, settings.get(oldLabel));
         }
      });
      JsonObject migrated = new JsonObject();
      migrated.add(mod.name, settings);
      super.load(migrated);
   }

   @Override
   public JsonObject serialize() {
      return this.save();
   }

   @Override
   public Module deserialize(JsonObject jsonObject) {
      if (jsonObject.has(this.mod.name)) {
         this.load(jsonObject);
      }
      return this;
   }

   @Override
   public int compareTo(@NotNull Module module) {
      return this.nameKey.compareTo(module.nameKey);
   }

   public String getNameId() {
      return this.nameKey.toLowerCase().replace(' ', '-');
   }

   public int getRotationPriorityOffset() {
      return 0;
   }

   public int rotationPriority() {
      return this.getRotationPriorityOffset();
   }

   public boolean isInitialized() {
      return this.initialized;
   }

   public boolean isEnabledByDefault() {
      return this.enabledByDefault;
   }

   public Runnable getInitPostRunnable() {
      return this.initPostRunnable;
   }

   public KeyBind getBind() {
      return this.bind;
   }

   public String getDescription() {
      return this.description;
   }

   public RandomSource getRandom() {
      return this.random;
   }

   public boolean isVisible() {
      return this.visible;
   }

   public void setVisible(boolean visible) {
      this.visible = visible;
   }

   public Category getCategory() {
      return this.category;
   }

   public String getName() {
      return this.nameKey;
   }

   public String getDisplayName() {
      return this.name;
   }

   public String getInfoText() {
      return this.infoText;
   }

   public void setSuffix(String infoText) {
      this.infoText = infoText;
   }
}
