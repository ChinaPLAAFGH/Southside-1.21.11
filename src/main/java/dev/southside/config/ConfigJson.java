package dev.southside.config;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

public final class ConfigJson {
   private ConfigJson() {}

   public static JsonObject read(Path file) throws IOException {
      try (var reader = Files.newBufferedReader(file)) {
         if (JsonParser.parseReader(reader) instanceof JsonObject root) return root;
         throw new IOException("Expected a JSON object in " + file);
      } catch (JsonParseException e) {
         throw new IOException("Cannot read JSON from " + file + ": " + e.getMessage(), e);
      }
   }

   public static void write(Path file, Gson gson, JsonObject root) throws IOException {
      Path directory = file.toAbsolutePath().getParent();
      Files.createDirectories(directory);
      Path temporary = Files.createTempFile(directory, ".southside-", ".tmp");
      try {
         Files.writeString(temporary, gson.toJson(root) + System.lineSeparator());
         try {
            Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
         } catch (AtomicMoveNotSupportedException e) {
            Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
         }
      } catch (RuntimeException e) {
         throw new IOException("Cannot write JSON to " + file, e);
      } finally {
         Files.deleteIfExists(temporary);
      }
   }
}
