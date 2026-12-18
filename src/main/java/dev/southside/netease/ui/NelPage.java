package dev.southside.netease.ui;

import cc.polyfrost.oneconfig.gui.elements.BasicButton;
import cc.polyfrost.oneconfig.gui.pages.Page;
import cc.polyfrost.oneconfig.utils.color.ColorPalette;
import dev.southside.netease.NelScreen;

/** Binds shared OneConfig pages to the embedded NEL screen's operations. */
public abstract class NelPage extends Page {
    protected final NelScreen screen;

    protected NelPage(NelScreen screen, String title) {
        super(title);
        this.screen = screen;
    }

    protected BasicButton button(int width, int height, String text, Runnable action) {
        BasicButton button = new BasicButton(width, height, text, ColorPalette.PRIMARY);
        button.setClickAction(() -> screen.defer(action));
        return button;
    }
}
