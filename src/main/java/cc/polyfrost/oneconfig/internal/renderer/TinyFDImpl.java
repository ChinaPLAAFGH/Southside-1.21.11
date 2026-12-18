package cc.polyfrost.oneconfig.internal.renderer;

import cc.polyfrost.oneconfig.renderer.TinyFD;
import java.io.File;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

public class TinyFDImpl implements TinyFD {
   @Override
   public File openSaveSelector(@Nullable String title, @Nullable String defaultFilePath,
                                @Nullable String[] filterPatterns, @Nullable String filterDescription) {
      try (MemoryStack stack = MemoryStack.stackPush()) {
         PointerBuffer patterns = stringsToPointerBuffer(stack, filterPatterns);
         String path = TinyFileDialogs.tinyfd_saveFileDialog(
            title == null ? "Save" : title, defaultFilePath, patterns, filterDescription
         );
         return path == null ? null : new File(path);
      }
   }

   @Override
   public File openFileSelector(@Nullable String title, @Nullable String defaultFilePath,
                                @Nullable String[] filterPatterns, @Nullable String filterDescription) {
      try (MemoryStack stack = MemoryStack.stackPush()) {
         PointerBuffer patterns = stringsToPointerBuffer(stack, filterPatterns);
         String path = TinyFileDialogs.tinyfd_openFileDialog(
            title == null ? "Open file" : title, defaultFilePath, patterns, filterDescription, false
         );
         return path == null ? null : new File(path);
      }
   }

   @Override
   public File[] openMultiFileSelector(@Nullable String title, @Nullable String defaultFilePath,
                                       @Nullable String[] filterPatterns, @Nullable String filterDescription) {
      try (MemoryStack stack = MemoryStack.stackPush()) {
         PointerBuffer patterns = stringsToPointerBuffer(stack, filterPatterns);
         String paths = TinyFileDialogs.tinyfd_openFileDialog(
            title == null ? "Open files" : title, defaultFilePath, patterns, filterDescription, true
         );
         if (paths == null) {
            return null;
         }
         String[] selectedPaths = paths.split("\\|");
         File[] files = new File[selectedPaths.length];
         for (int index = 0; index < selectedPaths.length; index++) {
            files[index] = new File(selectedPaths[index]);
         }
         return files;
      }
   }

   @Override
   public File openFolderSelector(@Nullable String title, @Nullable String defaultFolderPath) {
      String path = TinyFileDialogs.tinyfd_selectFolderDialog(title == null ? "Select folder" : title, defaultFolderPath);
      return path == null ? null : new File(path);
   }

   @Override
   public boolean showMessageBox(String title, String message, @NotNull String dialog, String icon, boolean defaultValue) {
      return TinyFileDialogs.tinyfd_messageBox(title, message, dialog, icon, defaultValue);
   }

   @Override
   public int showNotification(String title, String message, String icon) {
      return TinyFileDialogs.tinyfd_notifyPopup(title, message, icon);
   }

   private static PointerBuffer stringsToPointerBuffer(MemoryStack stack, @Nullable String[] strings) {
      if (strings == null || strings.length == 0) {
         return null;
      }
      PointerBuffer pointers = stack.mallocPointer(strings.length);
      for (String string : strings) {
         pointers.put(stack.UTF8(string));
      }
      return pointers.flip();
   }
}
