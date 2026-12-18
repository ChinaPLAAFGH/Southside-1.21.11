package dev.southside.render;

import com.mojang.blaze3d.platform.NativeImage;
import dev.southside.Southside;
import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.metadata.IIOMetadataNode;
import javax.imageio.stream.ImageInputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

public class StickerManager {
   public static final Minecraft minecraftClient = Minecraft.getInstance();
   public static final int DISPLAY_SIZE = 64;
   public static final String[] DEFAULT_STICKER_FILES = {
      "sh1t.gif",
      "button.gif",
      "hot.gif",
      "pig.gif",
      "sweat.gif"
   };
   public final File stickersDirectory;
   public final Map<String, StickerManager.StickerAnimation> stickers = new LinkedHashMap<>();
   public String selectedSticker = null;

   public void extractDefaultStickers() {
      for (String fileName : DEFAULT_STICKER_FILES) {
         File destination = new File(this.stickersDirectory, fileName);
         if (!destination.exists()) {
            try (InputStream resourceStream = this.getClass().getResourceAsStream("/assets/southside/stickers/" + fileName)) {
               if (resourceStream != null) {
                  Files.copy(resourceStream, destination.toPath(), StandardCopyOption.REPLACE_EXISTING);
               }
            } catch (IOException ioException) {
               Southside.LOGGER.warn("Failed to extract default sticker: " + fileName, (Throwable)ioException);
            }
         }
      }
   }

   public BufferedImage copyImage(BufferedImage sourceImage) {
      BufferedImage copy = new BufferedImage(sourceImage.getWidth(), sourceImage.getHeight(), 2);
      Graphics2D graphics = copy.createGraphics();
      graphics.drawImage(sourceImage, 0, 0, null);
      graphics.dispose();
      return copy;
   }

   public void reload() {
      for (StickerManager.StickerAnimation animation : this.stickers.values()) {
         this.destroyAnimationTextures(animation);
      }

      this.stickers.clear();
      this.selectedSticker = null;
      File[] stickerFiles = this.stickersDirectory.listFiles((java.io.FilenameFilter)StickerManager::isSupportedStickerFile);
      if (stickerFiles != null) {
         for (File stickerFile : stickerFiles) {
            try {
               String fileName = stickerFile.getName();
               String lowercaseName = fileName.toLowerCase();
               if (lowercaseName.endsWith(".gif")) {
                  this.loadGifSticker(fileName, stickerFile);
               } else {
                  this.loadStaticSticker(fileName, stickerFile);
               }
            } catch (Exception exception) {
               Southside.LOGGER.warn("Failed to load sticker: " + stickerFile.getName(), (Throwable)exception);
            }
         }
      }
   }

   public StickerManager.StickerRenderInfo getSelectedRenderInfo() {
      if (this.selectedSticker == null) {
         return null;
      } else {
         StickerManager.StickerAnimation animation = this.stickers.get(this.selectedSticker);
         if (animation != null && animation.frames.length != 0) {
            Identifier frameTexture;
            if (animation.animated && animation.frames.length > 1) {
               long cycleTimeMs = System.currentTimeMillis() % animation.totalDurationMs;
               long elapsedFrameTimeMs = 0L;
               int frameIndex = 0;

               for (int candidateFrame = 0; candidateFrame < animation.frames.length; candidateFrame++) {
                  elapsedFrameTimeMs += (long)animation.frames[candidateFrame].delayMs;
                  if (cycleTimeMs < elapsedFrameTimeMs) {
                     frameIndex = candidateFrame;
                     break;
                  }
               }

               frameTexture = animation.frames[frameIndex].identifier;
            } else {
               frameTexture = animation.frames[0].identifier;
            }

            int displayHeight;
            int displayWidth;
            if (animation.width >= animation.height) {
               displayWidth = 64;
               displayHeight = (int)((float)animation.height / (float)animation.width * 64.0F);
            } else {
               displayHeight = 64;
               displayWidth = (int)((float)animation.width / (float)animation.height * 64.0F);
            }

            return new StickerManager.StickerRenderInfo(frameTexture, displayWidth, displayHeight);
         } else {
            return null;
         }
      }
   }

   public void selectSticker(String stickerName) {
      if (this.stickers.containsKey(stickerName)) {
         this.selectedSticker = stickerName;
      }
   }

   public static void destroyFrameTexture(StickerManager.StickerFrame frame) {
      minecraftClient.getTextureManager().release(frame.identifier);
   }

   public void loadGifSticker(String stickerName, File stickerFile) throws IOException {
      ImageReader gifReader = ImageIO.getImageReadersByFormatName("gif").next();

      try (ImageInputStream gifStream = ImageIO.createImageInputStream(stickerFile)) {
         gifReader.setInput(gifStream);
         int frameCount = gifReader.getNumImages(true);
         if (frameCount == 0) {
            return;
         }

         ArrayList frames = new ArrayList();
         int canvasWidth = 0;
         int canvasHeight = 0;
         long totalDurationMs = 0L;
         BufferedImage canvas = null;
         BufferedImage savedCanvas = null;

         for (int frameIndex = 0; frameIndex < frameCount; frameIndex++) {
            BufferedImage frameImage = gifReader.read(frameIndex);
            IIOMetadata frameMetadata = gifReader.getImageMetadata(frameIndex);
            int frameLeft = 0;
            int frameTop = 0;

            try {
               IIOMetadataNode frameMetadataTree = (IIOMetadataNode)frameMetadata.getAsTree("javax_imageio_gif_image_1.0");
               NodeList imageDescriptors = frameMetadataTree.getElementsByTagName("ImageDescriptor");
               if (imageDescriptors.getLength() > 0) {
                  Node imageDescriptor = imageDescriptors.item(0);
                  frameLeft = Integer.parseInt(imageDescriptor.getAttributes().getNamedItem("imageLeftPosition").getNodeValue());
                  frameTop = Integer.parseInt(imageDescriptor.getAttributes().getNamedItem("imageTopPosition").getNodeValue());
               }
            } catch (Exception exception) {
            }

            if (canvas == null) {
               canvasWidth = Math.max(frameImage.getWidth() + frameLeft, frameImage.getWidth());
               canvasHeight = Math.max(frameImage.getHeight() + frameTop, frameImage.getHeight());

               try {
                  IIOMetadataNode streamMetadataTree = (IIOMetadataNode)gifReader.getStreamMetadata().getAsTree("javax_imageio_gif_stream_1.0");
                  NodeList screenDescriptors = streamMetadataTree.getElementsByTagName("LogicalScreenDescriptor");
                  if (screenDescriptors.getLength() > 0) {
                     Node screenDescriptor = screenDescriptors.item(0);
                     canvasWidth = Integer.parseInt(screenDescriptor.getAttributes().getNamedItem("logicalScreenWidth").getNodeValue());
                     canvasHeight = Integer.parseInt(screenDescriptor.getAttributes().getNamedItem("logicalScreenHeight").getNodeValue());
                  }
               } catch (Exception exception2) {
               }

               canvas = new BufferedImage(canvasWidth, canvasHeight, 2);
            }

            int disposalMethod = this.getGifDisposalMethod(frameMetadata);
            if (disposalMethod == 3) {
               savedCanvas = this.copyImage(canvas);
            }

            Graphics2D graphics = canvas.createGraphics();
            graphics.drawImage(frameImage, frameLeft, frameTop, null);
            graphics.dispose();
            int delayMs = this.getGifFrameDelayMs(frameMetadata);
            if (delayMs <= 0) {
               delayMs = 100;
            }

            Identifier frameTexture = Identifier.fromNamespaceAndPath("southside", "sticker/" + this.sanitizeTextureName(stickerName) + "_f" + frameIndex);
            NativeImage nativeFrame = this.toNativeImage(canvas);
            DynamicTexture frameTextureData = new DynamicTexture(() -> "Southside sticker frame", nativeFrame);
            minecraftClient.execute(() -> registerGifTexture(frameTexture, frameTextureData));
            frames.add(new StickerManager.StickerFrame(frameTexture, delayMs));
            totalDurationMs += (long)delayMs;
            if (disposalMethod == 2) {
               Graphics2D clearGraphics = canvas.createGraphics();
               clearGraphics.setComposite(AlphaComposite.Clear);
               clearGraphics.fillRect(frameLeft, frameTop, frameImage.getWidth(), frameImage.getHeight());
               clearGraphics.setComposite(AlphaComposite.SrcOver);
               clearGraphics.dispose();
            } else {
               byte restorePreviousCode = 3;
               if (disposalMethod == restorePreviousCode && savedCanvas != null) {
                  canvas = savedCanvas;
               }
            }
         }

         StickerManager.StickerAnimation animation = new StickerManager.StickerAnimation();
         animation.frames = (StickerManager.StickerFrame[])frames.toArray(new StickerManager.StickerFrame[0]);
         animation.totalDurationMs = totalDurationMs;
         animation.animated = true;
         animation.width = canvasWidth;
         animation.height = canvasHeight;
         this.stickers.put(stickerName, animation);
      } finally {
         gifReader.dispose();
      }
   }

   public void destroyAnimationTextures(StickerManager.StickerAnimation animation) {
      for (StickerManager.StickerFrame frame : animation.frames) {
         minecraftClient.execute(() -> destroyFrameTexture(frame));
      }
   }

   public String sanitizeTextureName(String stickerName) {
      return stickerName.toLowerCase().replaceAll("[^a-z0-9._-]", "_");
   }

   public String getSelectedStickerName() {
      return this.selectedSticker;
   }

   public static boolean isSupportedStickerFile(File directory, String fileName) {
      String lowercaseName = fileName.toLowerCase();
      return (lowercaseName.endsWith(".png") || lowercaseName.endsWith(".gif"));
   }

   public static void registerGifTexture(Identifier textureId, DynamicTexture texture) {
      minecraftClient.getTextureManager().register(textureId, texture);
   }

   public int getGifDisposalMethod(IIOMetadata frameMetadata) {
      try {
         Node metadataTree = frameMetadata.getAsTree("javax_imageio_gif_image_1.0");
         NodeList childNodes = metadataTree.getChildNodes();

         for (int childIndex = 0; childIndex < childNodes.getLength(); childIndex++) {
            Node child = childNodes.item(childIndex);
            if ("GraphicControlExtension".equals(child.getNodeName())) {
               String disposalName = child.getAttributes().getNamedItem("disposalMethod").getNodeValue();
               return switch (disposalName) {
                  case "restoreToBackgroundColor" -> 2;
                  case "restoreToPrevious" -> 3;
                  default -> 0;
               };
            }
         }
      } catch (Exception exception) {
      }

      return 0;
   }

   public NativeImage toNativeImage(BufferedImage sourceImage) {
      int width = sourceImage.getWidth();
      int height = sourceImage.getHeight();
      NativeImage nativeImage = new NativeImage(width, height, false);

      for (int y = 0; y < height; y++) {
         for (int x = 0; x < width; x++) {
            int argb = sourceImage.getRGB(x, y);
            nativeImage.setPixel(x, y, argb);
         }
      }

      return nativeImage;
   }

   public StickerManager() {
      this.stickersDirectory = new File(Southside.DIRECTORY, "stickers");
      if (!this.stickersDirectory.exists()) {
         this.stickersDirectory.mkdirs();
      }

      this.extractDefaultStickers();
      this.reload();
   }

   public int getGifFrameDelayMs(IIOMetadata frameMetadata) {
      try {
         Node metadataTree = frameMetadata.getAsTree("javax_imageio_gif_image_1.0");
         NodeList childNodes = metadataTree.getChildNodes();

         for (int childIndex = 0; childIndex < childNodes.getLength(); childIndex++) {
            Node child = childNodes.item(childIndex);
            if ("GraphicControlExtension".equals(child.getNodeName())) {
               String delayHundredths = child.getAttributes().getNamedItem("delayTime").getNodeValue();
               return Integer.parseInt(delayHundredths) * 10;
            }
         }
      } catch (Exception exception) {
      }

      return 100;
   }

   public void loadStaticSticker(String stickerName, File stickerFile) throws IOException {
      Identifier textureId = Identifier.fromNamespaceAndPath("southside", "sticker/" + this.sanitizeTextureName(stickerName));

      try (FileInputStream imageStream = new FileInputStream(stickerFile)) {
         NativeImage nativeImage = NativeImage.read(imageStream);
         DynamicTexture texture = new DynamicTexture(() -> "Southside sticker", nativeImage);
         minecraftClient.execute(() -> registerStaticTexture(textureId, texture));
         StickerManager.StickerAnimation animation = new StickerManager.StickerAnimation();
         animation.frames = new StickerManager.StickerFrame[]{new StickerManager.StickerFrame(textureId, 0)};
         animation.totalDurationMs = 0L;
         animation.animated = false;
         animation.width = nativeImage.getWidth();
         animation.height = nativeImage.getHeight();
         this.stickers.put(stickerName, animation);
      }
   }

   public static void registerStaticTexture(Identifier textureId, DynamicTexture texture) {
      minecraftClient.getTextureManager().register(textureId, texture);
   }

   public List<String> getStickerNames() {
      return new ArrayList<>(this.stickers.keySet());
   }

   public void clearSelection() {
      this.selectedSticker = null;
   }

   public static class StickerAnimation {
      public StickerManager.StickerFrame[] frames;
      public long totalDurationMs;
      public boolean animated;
      public int width;
      public int height;

      private StickerAnimation() {
      }
   }

   public record StickerFrame(Identifier identifier, int delayMs) {
   }

   public record StickerRenderInfo(Identifier identifier, int width, int height) {
   }
}
