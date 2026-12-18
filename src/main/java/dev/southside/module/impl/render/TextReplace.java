package dev.southside.module.impl.render;

import cc.polyfrost.oneconfig.config.core.OneColor;
import cc.polyfrost.oneconfig.config.options.impl.Color;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import dev.southside.Southside;
import dev.southside.config.ConfigJson;
import dev.southside.module.Category;
import dev.southside.module.Module;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public final class TextReplace extends Module {
   private static final Path REPLACEMENTS_FILE = Southside.DIRECTORY.toPath().resolve("textreplace.json");
   private static final String LEGACY_REPLACEMENTS_KEY = "Replacements";
   public final Color replacementColor = new Color("Color", new OneColor(-10878977));
   private volatile Map<String, String> replacements = Map.of();
   private JsonObject unmigratedRules;
   private boolean replacementsLoaded;

   public TextReplace() {
      super(Category.Render, "TextReplace", "Replaces text displayed by the client");
   }

   @Override
   public void initialize() {
      super.initialize();
      this.registerToggleListener(enabled -> {
         try {
            Southside.INSTANCE.getModuleManager().getConfigStore().saveCurrent();
         } catch (IOException exception) {
            Southside.LOGGER.error("Failed to save TextReplace module state", exception);
         }
      });
   }

   public Map<String, String> getReplacements() {
      return this.replacements;
   }

   public synchronized void putReplacement(String before, String after) throws IOException {
      this.ensureReplacementsLoaded();
      Map<String, String> updated = new LinkedHashMap<>(this.replacements);
      updated.put(before, after);
      writeReplacements(updated);
      this.replacements = Collections.unmodifiableMap(updated);
   }

   public synchronized boolean removeReplacement(String before) throws IOException {
      this.ensureReplacementsLoaded();
      Map<String, String> updated = new LinkedHashMap<>(this.replacements);
      if (updated.remove(before) == null) {
         return false;
      }
      writeReplacements(updated);
      this.replacements = Collections.unmodifiableMap(updated);
      return true;
   }

   public synchronized void loadReplacements(JsonObject moduleConfigurations) {
      if (this.replacementsLoaded) {
         return;
      }
      if (moduleConfigurations.get(this.mod.name) instanceof JsonObject settings
         && settings.get(LEGACY_REPLACEMENTS_KEY) instanceof JsonObject legacyRules) {
         this.unmigratedRules = legacyRules;
         this.replacements = readReplacements(legacyRules);
      }
      try {
         this.ensureReplacementsLoaded();
      } catch (IOException exception) {
         Southside.LOGGER.error("Failed to load TextReplace rules from {}", REPLACEMENTS_FILE, exception);
      }
   }

   @Override
   public synchronized JsonObject save() {
      JsonObject settings = super.save();
      // Keep legacy data in the module configuration until it is safe to drop it.
      if (this.unmigratedRules != null) {
         settings.add(LEGACY_REPLACEMENTS_KEY, this.unmigratedRules);
      }
      return settings;
   }

   private void ensureReplacementsLoaded() throws IOException {
      if (this.replacementsLoaded) {
         return;
      }
      try (var reader = Files.newBufferedReader(REPLACEMENTS_FILE, StandardCharsets.UTF_8)) {
         if (!(JsonParser.parseReader(reader) instanceof JsonObject rules)) {
            throw new IOException("Expected a JSON object in " + REPLACEMENTS_FILE);
         }
         this.replacements = readReplacements(rules);
      } catch (NoSuchFileException exception) {
         if (this.unmigratedRules != null) {
            writeReplacements(this.replacements);
         }
      } catch (JsonParseException exception) {
         throw new IOException("Invalid JSON in " + REPLACEMENTS_FILE, exception);
      }
      this.unmigratedRules = null;
      this.replacementsLoaded = true;
   }

   private static Map<String, String> readReplacements(JsonObject rules) {
      Map<String, String> loaded = new LinkedHashMap<>();
      rules.entrySet().forEach(entry -> {
         if (!entry.getKey().isEmpty() && entry.getValue() instanceof JsonPrimitive value && value.isString()) {
            loaded.put(entry.getKey(), value.getAsString());
         }
      });
      return Collections.unmodifiableMap(loaded);
   }

   private static void writeReplacements(Map<String, String> replacements) throws IOException {
      JsonObject rules = new JsonObject();
      replacements.forEach(rules::addProperty);
      ConfigJson.write(REPLACEMENTS_FILE, Southside.GSON, rules);
   }
}
