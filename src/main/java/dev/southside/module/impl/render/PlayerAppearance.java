package dev.southside.module.impl.render;

import cc.polyfrost.oneconfig.config.options.impl.Button;
import cc.polyfrost.oneconfig.config.options.impl.Switch;
import com.mojang.blaze3d.platform.NativeImage;
import dev.southside.Southside;
import dev.southside.module.Category;
import dev.southside.module.Module;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

public class PlayerAppearance extends Module {
   private static final String TEXTURE_NAMESPACE = Southside.NAME.toLowerCase(Locale.ROOT);
   private static final Identifier DEFAULT_CAPE = Identifier.fromNamespaceAndPath(TEXTURE_NAMESPACE, "textures/cape/peiban.png");
   private static final Identifier DEFAULT_SKIN = Identifier.fromNamespaceAndPath(TEXTURE_NAMESPACE, "textures/skin/skin.png");
   private static final Identifier CUSTOM_CAPE = customTextureId("cape");
   private static final Identifier CUSTOM_SKIN = customTextureId("skin");

   public final Switch clientCape = new Switch("Client Cape", true);
   public final Switch playerSkin = new Switch("Player Skin", true);
   public final Switch dragonWings = new Switch("Dragon Wings", true);
   public final Button setCape = new Button("Set Cape", "File Selector", "cnm", 1, this::openCapeFileDialog);
   public final Button setSkin = new Button("Set Skin", "File Selector", "cnm", 1, this::openSkinFileDialog);

   private Identifier capeTexture;
   private Identifier skinTexture;
   private int textureGeneration;

   public PlayerAppearance() {
      super(Category.Render, "Player Appearance", "Allows you to change your player's appearance.");
   }

   private void openCapeFileDialog() {
      selectTexture("Select Cape", "cape", texture -> capeTexture = texture);
   }

   private void openSkinFileDialog() {
      selectTexture("Select Skin", "skin", texture -> skinTexture = texture);
   }

   private static String choosePngFile(String title) {
      try (MemoryStack stack = MemoryStack.stackPush()) {
         PointerBuffer filters = stack.mallocPointer(1);
         filters.put(stack.UTF8("*.png")).flip();
         return TinyFileDialogs.tinyfd_openFileDialog(title, null, filters, "PNG (*.png)", false);
      }
   }

   private void selectTexture(String title, String category, Consumer<Identifier> updateTexture) {
      String selectedPath = choosePngFile(title);
      if (selectedPath == null) {
         return;
      }

      NativeImage image = null;
      try {
         Path source = Path.of(selectedPath);
         image = readImage(source);
         Path destination = Southside.DIRECTORY.toPath().resolve(category + ".png");
         Files.createDirectories(destination.getParent());
         if (!Files.exists(destination) || !Files.isSameFile(source, destination)) {
            Files.copy(source, destination, StandardCopyOption.REPLACE_EXISTING);
         }
         if (isEnabled() || "skin".equals(category) && skinTexture != null) {
            NativeImage selectedImage = image;
            image = null;
            updateTexture.accept(registerTexture(category, selectedImage));
         }
      } catch (Exception exception) {
         Southside.LOGGER.warn("Failed to select custom {} texture: {}", category, selectedPath, exception);
      } finally {
         if (image != null) {
            image.close();
         }
      }
   }

   private static NativeImage readImage(Path path) throws IOException {
      try (InputStream input = Files.newInputStream(path)) {
         return NativeImage.read(input);
      }
   }

   private static Identifier customTextureId(String category) {
      return Identifier.fromNamespaceAndPath(TEXTURE_NAMESPACE, "textures/" + category + "/custom_" + category);
   }

   private static Identifier registerTexture(String category, NativeImage image) {
      DynamicTexture texture = null;
      boolean registered = false;
      try {
         texture = new DynamicTexture(() -> "Southside appearance", image);
         Identifier id = customTextureId(category);
         mc.getTextureManager().register(id, texture);
         registered = true;
         return id;
      } finally {
         if (!registered) {
            if (texture != null) {
               texture.close();
            } else {
               image.close();
            }
         }
      }
   }

   private static Identifier loadSavedTexture(String category, Identifier fallback) {
      Path path = Southside.DIRECTORY.toPath().resolve(category + ".png");
      if (!Files.isRegularFile(path)) {
         return fallback;
      }
      try {
         return registerTexture(category, readImage(path));
      } catch (Exception exception) {
         Southside.LOGGER.warn("Failed to load custom {} texture: {}", category, path, exception);
         return fallback;
      }
   }

   @Override
   public void onEnable() {
      int generation = ++textureGeneration;
      mc.execute(() -> {
         if (generation != textureGeneration) {
            return;
         }
         releaseTextures();
         capeTexture = loadSavedTexture("cape", DEFAULT_CAPE);
         skinTexture = loadSavedTexture("skin", DEFAULT_SKIN);
      });
      super.onEnable();
   }

   @Override
   public void onDisable() {
      int generation = ++textureGeneration;
      mc.execute(() -> {
         if (generation == textureGeneration) {
            releaseTextures();
         }
      });
      super.onDisable();
   }

   private void releaseTextures() {
      if (CUSTOM_CAPE.equals(capeTexture)) {
         mc.getTextureManager().release(CUSTOM_CAPE);
      }
      if (CUSTOM_SKIN.equals(skinTexture)) {
         mc.getTextureManager().release(CUSTOM_SKIN);
      }
      capeTexture = null;
      skinTexture = null;
   }

   public Identifier getCapeTexture() {
      return capeTexture;
   }

   public Identifier getSkinTexture() {
      return skinTexture;
   }

   /** The offline menu preview also uses the saved skin while the module is disabled. */
   public Identifier getMenuSkinTexture() {
      if (skinTexture == null) {
         skinTexture = loadSavedTexture("skin", DEFAULT_SKIN);
      }
      return skinTexture;
   }
}
