package dev.southside.gui.menu;

import dev.southside.world.MenuIslandWorld;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;

/** Secondary entry to the island, placed outside the menu's button column. */
final class MenuJoinButton {
    private MenuJoinButton() {}

    static void render(GuiGraphics context, Screen screen, float mouseX, float mouseY) {
        Bounds bounds = bounds(screen);
        boolean joining = MenuIslandWorld.isJoining();
        MenuTheme.secondaryButton(context, bounds.x, bounds.y, bounds.width, bounds.height,
                joining ? "正在进入…" : "加入空岛", !joining && bounds.contains(mouseX, mouseY), bounds.fontSize);
    }

    static boolean click(Screen screen, double x, double y) {
        if (!bounds(screen).contains(x, y)) return false;
        // Consume the click even while joining so it cannot break a block behind the button.
        if (!MenuIslandWorld.isJoining()) MenuIslandWorld.join(Minecraft.getInstance().screen);
        return true;
    }

    private static Bounds bounds(Screen screen) {
        var window = Minecraft.getInstance().getWindow();
        var view = MenuScreens.viewport(screen);
        float scale = view.scale();
        float width = 124 * scale, height = 36 * scale;
        return new Bounds(window.getGuiScaledWidth() - view.x() - width,
                window.getGuiScaledHeight() - view.y() - height, width, height, 14 * scale);
    }

    private record Bounds(float x, float y, float width, float height, float fontSize) {
        boolean contains(double mouseX, double mouseY) {
            return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
        }
    }
}
