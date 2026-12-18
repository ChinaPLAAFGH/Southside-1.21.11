package cc.polyfrost.oneconfig.libs.universal;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

public abstract class UScreen extends Screen {
   public static final Companion Companion = new Companion();
   private final boolean restoreCurrentGuiOnClose;
   private int newGuiScale;
   private String unlocalizedName;
   private int guiScaleToRestore;
   private final Screen screenToRestore;

   public UScreen(boolean restoreCurrentGuiOnClose, int newGuiScale, String unlocalizedName) {
      super(Component.literal("one_config"));
      this.restoreCurrentGuiOnClose = restoreCurrentGuiOnClose;
      this.newGuiScale = newGuiScale;
      this.unlocalizedName = unlocalizedName;
      this.guiScaleToRestore = -1;
      this.screenToRestore = restoreCurrentGuiOnClose ? Companion.getCurrentScreen() : null;
   }

   public UScreen(boolean restoreCurrentGuiOnClose, int newGuiScale) {
      this(restoreCurrentGuiOnClose, newGuiScale, null);
   }

   public UScreen(boolean restoreCurrentGuiOnClose, GuiScale newGuiScale) {
      this(restoreCurrentGuiOnClose, newGuiScale.ordinal());
   }

   public UScreen(boolean restoreCurrentGuiOnClose, String unlocalizedName) {
      this(restoreCurrentGuiOnClose, 0, unlocalizedName);
   }

   public UScreen(boolean restoreCurrentGuiOnClose) {
      this(restoreCurrentGuiOnClose, 0, null);
   }

   public UScreen() {
      this(false, 0, null);
   }

   @Override
   public final void init() {
      updateGuiScale();
      initScreen(width, height);
   }

   public void updateGuiScale() {
   }

   public void initScreen(int width, int height) {
      super.init();
   }

   @Override
   public final void render(GuiGraphics context, int mouseX, int mouseY, float partialTicks) {
      onDrawScreenCompat(new UMatrixStack(), context, mouseX, mouseY, partialTicks);
   }

   private void onDrawScreenCompat(UMatrixStack matrices, GuiGraphics context, int mouseX, int mouseY, float partialTicks) {
      UMatrixStack.Compat.INSTANCE.runLegacyMethod(matrices, () -> {
         onDrawScreen(context, mouseX, mouseY, partialTicks);
         return null;
      });
   }

   public void onDrawScreen(GuiGraphics context, int mouseX, int mouseY, float partialTicks) {
      onDrawScreen(UMatrixStack.Compat.INSTANCE.get(), context, mouseX, mouseY, partialTicks);
   }

   public void onDrawScreen(UMatrixStack matrices, GuiGraphics context, int mouseX, int mouseY, float partialTicks) {
      matrices.runWithGlobalState(() -> {
         super.render(context, mouseX, mouseY, partialTicks);
         return null;
      });
   }

   @Override
   public void renderBackground(GuiGraphics context, int mouseX, int mouseY, float partialTicks) {
      onDrawBackgroundCompat(new UMatrixStack(), context, partialTicks);
   }

   public final void onDrawBackgroundCompat(UMatrixStack matrices, GuiGraphics context, float partialTicks) {
      UMatrixStack.Compat.INSTANCE.runLegacyMethod(matrices, () -> {
         onDrawBackground(context, partialTicks);
         return null;
      });
   }

   public void onDrawBackground(GuiGraphics context, float partialTicks) {
      onDrawBackground(UMatrixStack.Compat.INSTANCE.get(), context, partialTicks);
   }

   public void onDrawBackground(UMatrixStack matrices, GuiGraphics context, float partialTicks) {
      matrices.runWithGlobalState(() -> {
         renderPanorama(context, partialTicks);
         return null;
      });
   }

   @Override
   public void renderPanorama(GuiGraphics context, float partialTicks) {
      if (minecraft.level == null) {
         super.renderPanorama(context, partialTicks);
      }
   }

   @Override
   public boolean keyPressed(net.minecraft.client.input.KeyEvent event) { return keyPressed(event.key(), event.scancode(), event.modifiers()); }

   public final boolean keyPressed(int keyCode, int scanCode, int modifiers) {
      onKeyPressed(keyCode, scanCode, modifiers);
      return true;
   }

   public void onKeyPressed(int keyCode, int scanCode, int modifiers) {
      super.keyPressed(new net.minecraft.client.input.KeyEvent(keyCode, scanCode, modifiers));
   }

   @Override
   public boolean keyReleased(net.minecraft.client.input.KeyEvent event) { return keyReleased(event.key(), event.scancode(), event.modifiers()); }

   public final boolean keyReleased(int keyCode, int scanCode, int modifiers) {
      onKeyReleased(keyCode, scanCode, modifiers);
      return true;
   }

   public void onKeyReleased(int keyCode, int scanCode, int modifiers) {
   }

   @Override
   public boolean charTyped(net.minecraft.client.input.CharacterEvent event) { return charTyped((char) event.codepoint(), event.modifiers()); }

   public final boolean charTyped(char typedChar, int modifiers) {
      onCharTyped(typedChar, modifiers);
      return true;
   }

   public void onCharTyped(int codePoint, int modifiers) {
      super.charTyped(new net.minecraft.client.input.CharacterEvent(codePoint, modifiers));
   }

   @Override
   public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) { return mouseClicked(event.x(), event.y(), event.button()); }

   public final boolean mouseClicked(double mouseX, double mouseY, int mouseButton) {
      onMouseClicked(mouseX, mouseY, mouseButton);
      return true;
   }

   public void onMouseClicked(double mouseX, double mouseY, int mouseButton) {
      super.mouseClicked(new net.minecraft.client.input.MouseButtonEvent((double)((int)mouseX), (double)((int)mouseY), new net.minecraft.client.input.MouseButtonInfo(mouseButton, 0)), false);
   }

   @Override
   public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) { return mouseReleased(event.x(), event.y(), event.button()); }

   public final boolean mouseReleased(double mouseX, double mouseY, int mouseButton) {
      onMouseReleased(mouseX, mouseY, mouseButton);
      return true;
   }

   public void onMouseReleased(double mouseX, double mouseY, int mouseButton) {
      super.mouseReleased(new net.minecraft.client.input.MouseButtonEvent(mouseX, mouseY, new net.minecraft.client.input.MouseButtonInfo(mouseButton, 0)));
   }

   @Override
   public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double deltaX, double deltaY) { return mouseDragged(event.x(), event.y(), event.button(), deltaX, deltaY); }

   public final boolean mouseDragged(double mouseX, double mouseY, int mouseButton, double deltaX, double deltaY) {
      onMouseDragged(mouseX, mouseY, mouseButton, deltaX, deltaY);
      return true;
   }

   public void onMouseDragged(double mouseX, double mouseY, int mouseButton, double deltaX, double deltaY) {
      super.mouseDragged(new net.minecraft.client.input.MouseButtonEvent(mouseX, mouseY, new net.minecraft.client.input.MouseButtonInfo(mouseButton, 0)), deltaX, deltaY);
   }

   @Override
   public final boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
      onMouseScrolled(verticalAmount);
      return true;
   }

   public void onMouseScrolled(double amount) {
   }

   @Override
   public final void tick() {
      onTick();
   }

   public void onTick() {
      super.tick();
   }

   @Override
   public final void onClose() {
      try {
         onScreenClose();
      } finally {
         super.onClose();
      }
   }

   public void onScreenClose() {
   }

   public boolean shouldPause() { return isPauseScreen(); }

   public boolean isPauseScreen() {
      return false;
   }

   public final void restorePreviousScreen() {
      Companion.displayScreen(screenToRestore);
   }

   public static Screen getCurrentScreen() {
      return Companion.getCurrentScreen();
   }

   public static void displayScreen(Screen screen) {
      Companion.displayScreen(screen);
   }

   public final boolean getRestoreCurrentGuiOnClose() {
      return restoreCurrentGuiOnClose;
   }

   public int getNewGuiScale() {
      return newGuiScale;
   }

   public void setNewGuiScale(int newGuiScale) {
      this.newGuiScale = newGuiScale;
   }

   public String getUnlocalizedName() {
      return unlocalizedName;
   }

   public void setUnlocalizedName(String unlocalizedName) {
      this.unlocalizedName = unlocalizedName;
   }

   public enum GuiScale {
      Auto,
      Small,
      Medium,
      Large,
      VeryLarge;

      private static final int guiScaleOverride = Integer.parseInt(System.getProperty("essential.guiScaleOverride", "-1"));

      public static GuiScale fromNumber(int number) {
         return values()[number];
      }

      public static GuiScale scaleForScreenSize() {
         return scaleForScreenSize(650);
      }

      public static GuiScale scaleForScreenSize(int step) {
         if (guiScaleOverride != -1) {
            return fromNumber(Mth.clamp(guiScaleOverride, 0, 4));
         }

         int width = UResolution.getViewportWidth();
         int height = UResolution.getScaledHeight();
         int widthScale = Mth.clamp(width / step, 1, 4);
         int heightScale = Mth.clamp(height / (step / 16 * 9), 1, 4);
         return fromNumber(Math.min(widthScale, heightScale));
      }
   }

   public static final class Companion {
      private Companion() {
      }

      public Screen getCurrentScreen() {
         return UMinecraft.getMinecraft().screen;
      }

      public void displayScreen(Screen screen) {
         UMinecraft.getMinecraft().setScreen(screen);
      }
   }
}
