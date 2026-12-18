package dev.southside.config;

import com.google.gson.JsonObject;
import dev.southside.Southside;
import dev.southside.module.Module;
import java.io.IOException;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;

/** Owns the running module file and the identical on-disk format used by presets. */
public final class ModuleConfigStore {
   private final Path currentFile;
   private final List<Module> modules;
   private boolean writable;
   private boolean applying;

   public ModuleConfigStore(Path currentFile, List<Module> modules) {
      this.currentFile = currentFile;
      this.modules = modules;
   }

   public synchronized void restore(Consumer<JsonObject> loadReplacements) throws IOException {
      JsonObject root = new JsonObject();
      try {
         root = ConfigJson.read(currentFile);
      } catch (NoSuchFileException ignored) {
         // First run: use the registered defaults.
      } finally {
         loadReplacements.accept(root);
      }
      if (!root.isEmpty() && modules.stream().map(module -> module.mod.name).noneMatch(root::has)) {
         throw new IOException("No registered modules found in " + currentFile);
      }
      apply(root, modules, false);
      writable = true;
      saveCurrent();
   }

   public synchronized void saveCurrent() throws IOException {
      // A module toggle listener can request a save in the middle of a restore or rollback.
      if (applying) return;
      requireWritable();
      saveSnapshot(currentFile);
   }

   public synchronized void saveSnapshot(Path file) throws IOException {
      ConfigJson.write(file, Southside.GSON, snapshot(modules));
   }

   public synchronized void loadPreset(Path file) throws IOException {
      requireWritable();
      apply(ConfigJson.read(file), modules, true);
   }

   public synchronized void reload(Module module) throws IOException {
      apply(ConfigJson.read(currentFile), List.of(module), false);
   }

   private void requireWritable() throws IOException {
      if (!writable) throw new IOException("Will not overwrite " + currentFile + "; fix its load error and restart.");
   }

   private static JsonObject snapshot(List<Module> selection) throws IOException {
      JsonObject result = new JsonObject();
      for (Module module : selection) {
         try {
            result.add(module.mod.name, module.serialize());
         } catch (RuntimeException e) {
            throw new IOException("Cannot serialize " + module.mod.name, e);
         }
      }
      return result;
   }

   private void apply(JsonObject root, List<Module> candidates, boolean installPreset) throws IOException {
      List<Module> selected = candidates.stream().filter(module -> root.has(module.mod.name)).toList();
      if (installPreset && selected.isEmpty()) throw new IOException("Preset contains no registered modules.");
      for (Module module : selected) {
         if (!root.get(module.mod.name).isJsonObject()) throw new IOException("Expected settings object for " + module.mod.name);
      }
      JsonObject before = snapshot(selected);
      int attempted = 0;
      applying = true;
      try {
         for (Module module : selected) {
            attempted++;
            load(module, root);
         }
         if (installPreset) saveSnapshot(currentFile);
      } catch (IOException | RuntimeException failure) {
         // Restore settings even if a later module or the final disk write failed.
         for (int i = 0; i < attempted; i++) {
            try {
               load(selected.get(i), before);
            } catch (IOException rollbackFailure) {
               writable = false;
               failure.addSuppressed(rollbackFailure);
               Southside.LOGGER.error("Could not restore settings; disabling writes to {}", currentFile, rollbackFailure);
            }
         }
         throw failure;
      } finally {
         applying = false;
      }
   }

   private static void load(Module module, JsonObject root) throws IOException {
      try {
         module.deserialize(root);
      } catch (RuntimeException e) {
         throw new IOException("Cannot load settings for " + module.mod.name + ": " + e.getMessage(), e);
      }
   }
}
