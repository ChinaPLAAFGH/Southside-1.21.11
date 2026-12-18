package cc.polyfrost.oneconfig.renderer;

import java.io.File;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface TinyFD {
   String QUESTION_ICON = "question";
   String ERROR_ICON = "error";
   String WARNING_ICON = "warning";
   String INFO_ICON = "info";
   String OK_DIALOG = "ok";
   String OK_CANCEL_DIALOG = "okcancel";
   String YES_NO_DIALOG = "yesno";
   String YES_NO_CANCEL_DIALOG = "yesnocancel";

   TinyFD INSTANCE = LwjglManager.INSTANCE.getTinyFD();

   File openSaveSelector(@Nullable String title, @Nullable String defaultFilePath,
                         @Nullable String[] filterPatterns, @Nullable String filterDescription);

   @Nullable
   File openFileSelector(@Nullable String title, @Nullable String defaultFilePath,
                         @Nullable String[] filterPatterns, @Nullable String filterDescription);

   File[] openMultiFileSelector(@Nullable String title, @Nullable String defaultFilePath,
                                @Nullable String[] filterPatterns, @Nullable String filterDescription);

   File openFolderSelector(@Nullable String title, @Nullable String defaultFolderPath);

   boolean showMessageBox(String title, String message, @NotNull String dialog, String icon, boolean defaultValue);

   int showNotification(String title, String message, String icon);
}
