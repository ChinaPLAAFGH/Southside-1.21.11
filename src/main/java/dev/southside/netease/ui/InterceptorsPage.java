package dev.southside.netease.ui;

import cc.polyfrost.oneconfig.gui.elements.BasicButton;
import cc.polyfrost.oneconfig.gui.elements.BasicElement;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import cc.polyfrost.oneconfig.utils.InputHandler;
import cc.polyfrost.oneconfig.utils.color.ColorPalette;
import dev.southside.data.InterceptedGame;
import dev.southside.data.ServerEndpoint;
import dev.southside.netease.NelRuntime;
import dev.southside.netease.NelScreen;
import java.util.ArrayList;
import java.util.List;

/** Local game connections using the same shared controls as the account list. */
public final class InterceptorsPage extends NelPage {
    private final List<InterceptorRow> rows = new ArrayList<>();
    private final BasicButton refreshButton;

    public InterceptorsPage(NelScreen screen) {
        super(screen, "Interceptors");
        refreshButton = button(100, BasicButton.SIZE_40, "Refresh", this::refreshInterceptors);
        refreshButton.setColorPalette(ColorPalette.SECONDARY);
    }

    public void refreshInterceptors() { screen.run("Fetching..", NelRuntime::games, this::setGames); }
    private void setGames(List<InterceptedGame> games) {
        rows.clear();
        for (var game : games) rows.add(new InterceptorRow(game));
    }

    @Override public int getMaxScrollHeight() { return Math.max(728, 128 + rows.size() * 76); }
    @Override public int drawStatic(long vg, int x, int y, InputHandler input) {
        var renderer = NanoVGHelper.INSTANCE;
        renderer.drawText(vg, "Interceptors", x + 45, y + 40, -1, 28, Fonts.BOLD);
        refreshButton.draw(vg, x + 921, y + 20, input);
        renderer.drawLine(vg, x + 55, y + 80, x + 1021, y + 80, 1, -14539994);
        renderer.drawText(vg, "SERVER", x + 71, y + 102, Integer.MAX_VALUE, 12, Fonts.SEMIBOLD);
        renderer.drawText(vg, "ROLE", x + 285, y + 102, Integer.MAX_VALUE, 12, Fonts.SEMIBOLD);
        renderer.drawText(vg, "ADDRESS", x + 796, y + 102, Integer.MAX_VALUE, 12, Fonts.SEMIBOLD);
        return 116;
    }

    @Override public void draw(long vg, int x, int y, InputHandler input) {
        if (rows.isEmpty()) {
            NanoVGHelper.INSTANCE.drawCenteredText(vg, "No interceptors", x + 528, y + 364, -855638017, 24, Fonts.REGULAR);
            return;
        }
        for (int i = 0; i < rows.size(); i++) rows.get(i).draw(vg, x + 55, y + 120 + i * 76, input);
    }

    private final class InterceptorRow extends BasicElement {
        private final InterceptedGame game;
        private final BasicButton joinButton = new BasicButton(88, BasicButton.SIZE_36, "Join", ColorPalette.PRIMARY);
        private final BasicButton stopButton = new BasicButton(88, BasicButton.SIZE_36, "Stop", ColorPalette.SECONDARY_DESTRUCTIVE);

        InterceptorRow(InterceptedGame game) {
            super(936, 64, ColorPalette.SECONDARY, false);
            this.game = game;
            joinButton.setClickAction(() -> screen.defer(() -> screen.connect(new ServerEndpoint(game.address(), game.guid()))));
            stopButton.setClickAction(() -> screen.defer(() -> screen.run("Stopping..",
                    runtime -> runtime.shutdownGame(game.guid()), InterceptorsPage.this::setGames)));
        }

        @Override public void draw(long vg, float x, float y, InputHandler input) {
            super.draw(vg, x, y, input);
            var renderer = NanoVGHelper.INSTANCE;
            renderer.drawText(vg, "布吉岛", x + 16, y + 32, -855638017, 18, Fonts.REGULAR);
            renderer.drawEllipsizedText(vg, game.role(), x + 230, y + 32, 270, -855638017, 18, Fonts.REGULAR);
            renderer.drawEllipsizedText(vg, game.address(), x + 741, y + 32, 180, -855638017, 16, Fonts.REGULAR);
            joinButton.draw(vg, x + 526, y + 14, input);
            stopButton.draw(vg, x + 624, y + 14, input);
        }
    }
}
