package dev.southside.gui.menu;

import dev.southside.Southside;
import dev.southside.gui.SouthsideMenuScreen;
import dev.southside.input.TextInputManager;
import dev.southside.module.impl.client.ClientSettings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;

/** Custom rendering and input apply only to Southside's main menu. */
public final class MenuScreens {
    private static final int PAGE_WIDTH = 440;
    private static boolean renderingPage;

    private MenuScreens() {}

    public static ClientSettings settings() {
        if (Southside.INSTANCE == null || Southside.INSTANCE.getModuleManager() == null) return null;
        return Southside.INSTANCE.getModuleManager().getModuleByClass(ClientSettings.class);
    }

    public static boolean enabled() {
        ClientSettings settings = settings();
        return settings != null && settings.customMainMenu.getValue();
    }

    public static boolean applies(Screen screen) {
        return screen instanceof SouthsideMenuScreen
                && Minecraft.getInstance().level == null && enabled();
    }

    public static Screen route(Screen previous, Screen next) {
        if (Minecraft.getInstance().level != null) return next;
        boolean customMainMenu = enabled();
        // Child screens can retain a Southside menu as their parent after the option is disabled.
        if (next instanceof SouthsideMenuScreen && !customMainMenu) next = new TitleScreen();
        else if ((next == null || next instanceof TitleScreen) && customMainMenu) next = new SouthsideMenuScreen();
        if (previous instanceof SouthsideMenuScreen || next instanceof SouthsideMenuScreen) {
            MenuScene.INSTANCE.releasePointer();
        }
        if (applies(next)) {
            page(next).shown();
        }
        return next;
    }

    public static boolean renderingPage() {
        return renderingPage;
    }

    public static MenuPage page(Screen screen) {
        return ((MenuPageHost) screen).menuPage();
    }

    public static int pageWidth(Screen screen, int original) {
        return applies(screen) ? PAGE_WIDTH : original;
    }

    public static int pageHeight(Screen screen, int original) {
        return applies(screen) ? calculateViewport(screen).pageHeight() : original;
    }

    public static Viewport viewport(Screen screen) {
        return calculateViewport(screen);
    }

    private static Viewport calculateViewport(Screen screen) {
        var window = Minecraft.getInstance().getWindow();
        float margin = Math.max(8, Math.min(24, window.getGuiScaledHeight() * 0.055F));
        float width = Math.min(window.getGuiScaledWidth() * 0.48F, window.getGuiScaledHeight() * 1.22F);
        width = Math.max(120, Math.min(width, window.getGuiScaledWidth() - margin * 2));
        float height = Math.max(80, window.getGuiScaledHeight() - margin * 2);
        float scale = width / PAGE_WIDTH;
        return new Viewport(margin, margin, width, height, scale, Math.round(height / scale));
    }

    public static void render(Screen screen, GuiGraphics context, int mouseX, int mouseY, float delta) {
        var client = Minecraft.getInstance();
        var window = client.getWindow();
        double pointerX = scalePointer(client.mouseHandler.xpos(), window.getScreenWidth(), window.getGuiScaledWidth());
        double pointerY = scalePointer(client.mouseHandler.ypos(), window.getScreenHeight(), window.getGuiScaledHeight());
        Viewport view = calculateViewport(screen);
        MenuScene.INSTANCE.render(context, (float) pointerX, (float) pointerY, !view.contains(pointerX, pointerY));
        MenuTheme.beginPage();
        context.pose().pushMatrix();
        context.pose().translate(view.x, view.y);
        context.pose().scale(view.scale, view.scale);
        boolean previous = renderingPage;
        renderingPage = true;
        context.enableScissor(0, 0, PAGE_WIDTH, view.pageHeight);
        try {
            page(screen).draw(context, (int) Math.floor(view.mouseX(pointerX)), (int) Math.floor(view.mouseY(pointerY)));
            MenuTheme.flush(context);
            } finally {
            renderingPage = previous;
            context.disableScissor();
            context.pose().popMatrix();
        }
        if (screen instanceof SouthsideMenuScreen) {
            MenuTheme.setClip(null);
            MenuJoinButton.render(context, screen, (float) pointerX, (float) pointerY);
            MenuTheme.flush(context);
        }
        TextInputManager.INSTANCE.renderPreedit(context);
    }

    private static double scalePointer(double position, int windowSize, int guiSize) {
        if (windowSize <= 0 || !Double.isFinite(position)) return guiSize * 0.5;
        double scaled = position / windowSize * guiSize;
        return Double.isFinite(scaled) && Float.isFinite((float) scaled) ? scaled : guiSize * 0.5;
    }

    public static boolean clickScene(Screen screen, double x, double y, int button) {
        screen.clearFocus();
        TextInputManager.INSTANCE.stopTextInput();
        if (button == 0 && screen instanceof SouthsideMenuScreen && MenuJoinButton.click(screen, x, y)) return true;
        return MenuScene.INSTANCE.mouseClicked(x, y, button);
    }

    public record Viewport(float x, float y, float width, float height, float scale, int pageHeight) {
        public double mouseX(double screenX) { return (screenX - x) / scale; }
        public double mouseY(double screenY) { return (screenY - y) / scale; }
        public boolean contains(double screenX, double screenY) {
            return screenX >= x && screenX < x + width && screenY >= y && screenY < y + height;
        }
    }
}
