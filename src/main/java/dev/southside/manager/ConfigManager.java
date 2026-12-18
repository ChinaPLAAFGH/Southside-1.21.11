package dev.southside.manager;

import dev.southside.Southside;
import dev.southside.config.ModuleConfigStore;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public class ConfigManager {
    private static final String FILE_EXTENSION = ".json";
    private final Path directory = Southside.DIRECTORY.toPath().resolve("configs");
    private final ModuleConfigStore store;

    public ConfigManager(ModuleConfigStore store) {
        this.store = store;
        try {
            Files.createDirectories(directory);
        } catch (IOException e) {
            Southside.LOGGER.error("Cannot create preset directory {}", directory, e);
        }
    }

    private Path presetFile(String name) {
        Path filename = Path.of(name + FILE_EXTENSION);
        if (name.isBlank() || !filename.toString().equals(name + FILE_EXTENSION) || !filename.equals(filename.getFileName())) {
            throw new IllegalArgumentException("Expected a preset name, not a path: " + name);
        }
        return directory.resolve(filename);
    }

    public void saveConfig(String name) throws IOException {
        store.saveSnapshot(presetFile(name));
    }

    public void loadConfig(String name) throws IOException {
        store.loadPreset(presetFile(name));
    }

    public void deleteConfig(String name) throws IOException {
        Path file = presetFile(name);
        if (!Files.isRegularFile(file)) throw new IOException("Not a preset file: " + file);
        Files.delete(file);
    }

    public List<String> listConfigs() throws IOException {
        try (var paths = Files.list(directory)) {
            return paths.filter(Files::isRegularFile).map(path -> path.getFileName().toString())
                    .filter(name -> name.endsWith(FILE_EXTENSION))
                    .map(name -> name.substring(0, name.length() - FILE_EXTENSION.length())).sorted().toList();
        }
    }

    public boolean configFileExists(String name) {
        try {
            return Files.isRegularFile(presetFile(name));
        } catch (IllegalArgumentException e) {
            return false;
        }
    }
}
