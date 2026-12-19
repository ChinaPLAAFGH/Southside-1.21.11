package cc.polyfrost.oneconfig.gui.pages;

import dev.southside.utils.render.Glass;
import cc.polyfrost.oneconfig.gui.elements.BasicButton;
import cc.polyfrost.oneconfig.gui.elements.Slider;
import cc.polyfrost.oneconfig.gui.elements.text.TextInputField;
import cc.polyfrost.oneconfig.internal.assets.Colors;
import cc.polyfrost.oneconfig.internal.assets.SVGs;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.asset.Image;
import cc.polyfrost.oneconfig.renderer.asset.SVG;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import cc.polyfrost.oneconfig.utils.InputHandler;
import cc.polyfrost.oneconfig.utils.color.ColorPalette;
import dev.southside.music.ImageCache;
import dev.southside.music.MusicController;
import dev.southside.music.netease.NeteaseClient;
import dev.southside.music.player.MusicPlayer;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/** Music layout and actions; editing, buttons, sliders and scrolling use shared controls. */
public class MusicPlayerPage extends Page {
    private static final int LEFT_W = 320;
    private static final int RIGHT_X = 376;
    private static final int RIGHT_W = 664;
    private static final int TOP_Y = 32;
    private static final int COVER = 320;
    private static final int ROW_H = 44;
    private static final int SEARCH_H = 40;
    private static final int LIST_VIEW_H = 604;

    private final MusicController controller = MusicController.get();
    private final TextInputField search = new TextInputField(RIGHT_W, SEARCH_H,
            "Search NetEase Cloud Music...", false, false, SVGs.SEARCH_SM, 12f);
    private final Slider seek = new Slider(LEFT_W, 0f, 1f, 0f, Slider.HORIZONTAL);
    private final Slider volume = new Slider(192, 0f, 100f, 80f, Slider.HORIZONTAL);
    private final BasicButton previous = iconButton(SVGs.Media.PREVIOUS, controller::playPrev);
    private final BasicButton next = iconButton(SVGs.Media.NEXT, controller::playNext);
    private final BasicButton play = new BasicButton(48, BasicButton.SIZE_48, SVGs.Media.PLAY, ColorPalette.PRIMARY);
    private final BasicButton shuffle = iconButton(SVGs.Media.SHUFFLE, () -> controller.shuffle = !controller.shuffle);
    private final BasicButton repeat = iconButton(SVGs.Media.REPEAT, () -> controller.loop = !controller.loop);
    private final BasicButton login = new BasicButton(LEFT_W, BasicButton.SIZE_32,
            "Sign in with QR to play VIP songs", ColorPalette.TERTIARY);
    private final BasicButton logout = new BasicButton(76, BasicButton.SIZE_32, "Logout", ColorPalette.TERTIARY);
    private final BasicButton closeLogin = iconButton(SVGs.X_CLOSE, controller::closeLogin);
    private final BasicButton refreshLogin = new BasicButton(176, BasicButton.SIZE_32,
            "Refresh QR", ColorPalette.SECONDARY);
    private final SongsPage songs = new SongsPage();

    public MusicPlayerPage() {
        super("Music");
        search.setInput(controller.getKeywords());
        search.setFontSize(14f);
        play.setClickAction(controller::togglePause);
        login.setClickAction(controller::openLogin);
        logout.setClickAction(controller::logout);
        refreshLogin.setClickAction(controller::openLogin);
        shuffle.setToggleable(true);
        repeat.setToggleable(true);
    }

    @Override
    public void draw(long vg, int x, int y, InputHandler input) {
        controller.ensureLoaded();
        search.draw(vg, x + RIGHT_X, y + TOP_Y, input);
        drawNowPlaying(vg, x + 16f, y + TOP_Y, input);

        NanoVGHelper nvg = NanoVGHelper.INSTANCE;
        float listY = y + TOP_Y + SEARCH_H + 16f;
        if (controller.getState() == MusicController.LoadState.LOADING) {
            nvg.drawText(vg, "Loading...", x + RIGHT_X, listY + 14f, Colors.WHITE_50, 13f, Fonts.SEMIBOLD);
        } else if (controller.getState() == MusicController.LoadState.ERROR) {
            nvg.drawEllipsizedText(vg, "Error: " + controller.getError(), x + RIGHT_X, listY + 14f,
                    RIGHT_W, Colors.ERROR_600, 13f, Fonts.WQY);
        } else if (controller.getResults().isEmpty()) {
            nvg.drawText(vg, "No results found", x + RIGHT_X, listY + 14f, Colors.WHITE_50, 13f, Fonts.SEMIBOLD);
        }
        songs.scrollWithDraw(vg, x + RIGHT_X, (int) (listY + 20f), input);
    }

    private void drawNowPlaying(long vg, float x, float y, InputHandler input) {
        NanoVGHelper nvg = NanoVGHelper.INSTANCE;
        NeteaseClient.Song song = controller.getCurrentSong();
        MusicPlayer player = MusicPlayer.INSTANCE;
        boolean loginView = controller.loginState != MusicController.LoginState.OFF
                && controller.loginState != MusicController.LoginState.LOGGED_IN;
        if (loginView) {
            drawLoginCard(vg, x, y, input);
        } else {
            Glass.panel(vg, x, y, COVER, COVER, 12f, Glass.Style.DARK, 1.0F, 8.0F);
            Image cover = song == null ? null : ImageCache.cover(song.coverUrl());
            if (cover != null) nvg.drawRoundImage(vg, cover, x, y, COVER, COVER, 12f);
            else nvg.drawSvg(vg, SVGs.Media.MUSIC, x + COVER / 2f - 18f, y + COVER / 2f - 18f,
                    36f, 36f, Colors.WHITE_50);
        }

        float infoY = y + COVER + 34f;
        nvg.drawEllipsizedText(vg, song == null ? "Nothing playing" : song.title(), x, infoY,
                LEFT_W, Colors.WHITE, 18f, Fonts.SEMIBOLD);
        nvg.drawEllipsizedText(vg, song == null ? "Search a song to start" : song.artist(), x, infoY + 22f,
                LEFT_W, Colors.WHITE_60, 13f, Fonts.WQY);

        long duration = player.getDurationMs() > 0 ? player.getDurationMs() : song == null ? 0L : song.durationMs();
        long position = Math.min(player.getPositionMs(), duration > 0 ? duration : player.getPositionMs());
        float timeY = infoY + 52f;
        float barY = timeY + 12f;
        nvg.drawText(vg, formatTime(position), x, timeY, Colors.WHITE_50, 10f, Fonts.REGULAR);
        String total = formatTime(duration);
        nvg.drawText(vg, total, x + LEFT_W - nvg.getTextWidth(vg, total, 10f, Fonts.REGULAR),
                timeY, Colors.WHITE_50, 10f, Fonts.REGULAR);

        seek.disable(duration <= 0 || player.getState() == MusicPlayer.State.ERROR);
        boolean seeking = seek.isDragging();
        if (!seeking) seek.setValue(duration > 0 ? Math.min(1f, position / (float) duration) : 0f);
        float oldPosition = seek.getValue();
        seek.draw(vg, x, barY - 2f, input);
        if (duration > 0 && (seeking || seek.isDragging()) && oldPosition != seek.getValue()) {
            player.seek((long) (seek.getValue() * duration));
        }

        float cy = barY + 48f;
        previous.draw(vg, x + 8f, cy - 18f, input);
        boolean loading = song != null && controller.isLoadingSong(song.id());
        play.disable(loading);
        play.setLeftIcon(loading ? null : player.getState() == MusicPlayer.State.PLAYING ? SVGs.Media.PAUSE : SVGs.Media.PLAY);
        play.draw(vg, x + 82f, cy - 24f, input);
        if (loading) nvg.drawSpinner(vg, x + 106f, cy, 9f, 2.5f);
        next.draw(vg, x + 164f, cy - 18f, input);
        shuffle.setToggled(controller.shuffle);
        repeat.setToggled(controller.loop);
        shuffle.draw(vg, x + LEFT_W - 76f, cy - 18f, input);
        repeat.draw(vg, x + LEFT_W - 36f, cy - 18f, input);

        float volumeY = cy + 56f;
        nvg.drawSvg(vg, SVGs.Media.VOLUME, x, volumeY - 8f, 16f, 16f, Colors.WHITE_50);
        if (!volume.isDragging()) volume.setValue(controller.volume);
        float oldVolume = volume.getValue();
        volume.draw(vg, x + 28f, volumeY - 4f, input);
        if (oldVolume != volume.getValue()) {
            controller.volume = Math.round(volume.getValue());
            player.setVolume(controller.volume / 100f);
        }
        if (player.getState() == MusicPlayer.State.ERROR && player.getError() != null) {
            nvg.drawEllipsizedText(vg, "Error: " + player.getError(), x, volumeY + 24f,
                    LEFT_W, Colors.ERROR_600, 10f, Fonts.WQY);
        }

        float userY = volumeY + 46f;
        if (controller.loginState == MusicController.LoginState.LOGGED_IN) {
            nvg.drawCircle(vg, x + 10f, userY + 10f, 10f, Colors.GRAY_500);
            Image avatar = ImageCache.thumbnail(controller.avatarUrl);
            if (avatar != null) nvg.drawRoundImage(vg, avatar, x, userY, 20f, 20f, 10f);
            nvg.drawEllipsizedText(vg, controller.nickname == null ? "Signed in" : controller.nickname,
                    x + 28f, userY + 14f, LEFT_W - 110f, Colors.WHITE, 12f, Fonts.WQY);
            logout.draw(vg, x + LEFT_W - 76f, userY - 6f, input);
        } else if (controller.loginState == MusicController.LoginState.OFF) {
            login.draw(vg, x, userY - 6f, input);
        }
    }

    private void drawLoginCard(long vg, float x, float y, InputHandler input) {
        NanoVGHelper nvg = NanoVGHelper.INSTANCE;
        Glass.panel(vg, x, y, COVER, COVER, 12f, Glass.Style.DARK, 1.0F, 8.0F);
        String title = "Scan to sign in";
        float titleWidth = nvg.getTextWidth(vg, title, 15f, Fonts.SEMIBOLD);
        nvg.drawText(vg, title, x + (COVER - titleWidth) / 2f, y + 36f, Colors.WHITE, 15f, Fonts.SEMIBOLD);
        closeLogin.draw(vg, x + COVER - 40f, y + 4f, input);

        float size = 176f;
        float qx = x + (COVER - size) / 2f;
        float qy = y + 64f;
        Glass.control(vg, qx - 4f, qy - 4f, size + 8f, size + 8f, 8f, Glass.Style.LIGHT, 1.0F);
        String key = controller.qrKey;
        if (key != null) {
            Image qr = ImageCache.cover(qrUrl(key));
            if (qr != null) nvg.drawImage(vg, qr, qx, qy, size, size);
        }
        if (controller.loginState == MusicController.LoginState.LOADING) {
            nvg.drawSpinner(vg, qx + size / 2f, qy + size / 2f, 12f, 2.5f);
        }
        String status = switch (controller.loginState) {
            case LOADING -> "Loading QR code...";
            case WAIT_SCAN -> "Waiting for scan...";
            case WAIT_CONFIRM -> "Scanned - confirm on phone";
            case EXPIRED -> "QR expired";
            default -> "";
        };
        boolean expired = controller.loginState == MusicController.LoginState.EXPIRED;
        float statusWidth = nvg.getTextWidth(vg, status, 12f, Fonts.REGULAR);
        nvg.drawText(vg, status, x + (COVER - statusWidth) / 2f, y + (expired ? 264f : 280f),
                expired ? Colors.ERROR_600 : Colors.WHITE_60, 12f, Fonts.REGULAR);
        if (expired) refreshLogin.draw(vg, qx, y + 282f, input);
    }

    private void drawSong(long vg, NeteaseClient.Song song, int index, float x, float y,
                          float width, float height, boolean hovered) {
        NanoVGHelper nvg = NanoVGHelper.INSTANCE;
        boolean loading = controller.isLoadingSong(song.id());
        boolean current = loading || song.id().equals(MusicPlayer.INSTANCE.getCurrentId());
        if (current || hovered) {
            Glass.control(vg, x, y, width - 8f, height - 4f, 8f,
                    current ? Glass.Style.ACCENT : Glass.Style.DARK, 1.0F);
        }
        if (current) nvg.drawRoundedRect(vg, x, y + 6f, 3f, height - 16f, Colors.PRIMARY_600, 1.5f);
        float thumbX = x + 8f;
        float thumbY = y + 2f;
        Glass.control(vg, thumbX, thumbY, 32f, 32f, 4f, Glass.Style.DARK, 1.0F);
        Image thumb = ImageCache.thumbnail(song.coverUrl());
        if (thumb != null) nvg.drawRoundImage(vg, thumb, thumbX, thumbY, 32f, 32f, 4f);
        nvg.drawEllipsizedText(vg, song.title(), x + 52f, thumbY + 12f, width - 148f,
                current ? Colors.PRIMARY_600 : Colors.WHITE_90, 13f, Fonts.WQY);
        nvg.drawEllipsizedText(vg, song.artist(), x + 52f, thumbY + 28f, width - 148f, Colors.WHITE_50, 11f, Fonts.WQY);
        if (loading) nvg.drawSpinner(vg, x + width - 24f, thumbY + 16f, 6f, 1.75f);
        else {
            String duration = formatTime(song.durationMs());
            nvg.drawText(vg, duration, x + width - 16f - nvg.getTextWidth(vg, duration, 10f, Fonts.REGULAR),
                    thumbY + 20f, Colors.WHITE_50, 10f, Fonts.REGULAR);
        }
    }

    @Override
    public void onKeyPressed(int keyCode) {
        boolean submit = search.isToggled() && (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER);
        search.keyPressed(keyCode);
        controller.setKeywords(search.getInput());
        if (submit) {
            controller.search(search.getInput().trim());
            songs.finishUpAndClose();
        }
    }

    @Override
    public void onCharTyped(int codePoint) {
        search.charTyped(codePoint);
        controller.setKeywords(search.getInput());
    }

    @Override
    public void onMouseClicked(double mouseX, double mouseY, int button) {
        search.onClick(button);
    }

    @Override
    public void onMouseReleased(double mouseX, double mouseY, int button) {
        search.onMouseReleased(button);
    }

    @Override
    public boolean onEscape() {
        return search.onEscape();
    }

    @Override
    public void finishUpAndClose() {
        super.finishUpAndClose();
        search.releaseTextInputFocus();
        search.onClose();
        seek.onClose();
        volume.onClose();
        songs.finishUpAndClose();
    }

    /** Song rows and pagination only; Page owns wheel input, clipping and scrollbar dragging. */
    private final class SongsPage extends Page {
        private static final int FOOTER_H = 60;
        private List<NeteaseClient.Song> items = List.of();
        private final BasicButton retry = new BasicButton(80, BasicButton.SIZE_32, "Retry", ColorPalette.SECONDARY);

        private SongsPage() {
            super("Songs");
            retry.setClickAction(controller::retryLoading);
        }

        @Override
        public void scrollWithDraw(long vg, int x, int y, InputHandler input) {
            items = controller.getResults();
            super.scrollWithDraw(vg, x, y, RIGHT_W, LIST_VIEW_H, input);
            if (items == controller.getResults() && items.size() * ROW_H + scroll - LIST_VIEW_H <= ROW_H * 4) {
                controller.loadMore();
            }
        }

        @Override
        public int getMaxScrollHeight() {
            return Math.max(LIST_VIEW_H, items.size() * ROW_H + FOOTER_H);
        }

        @Override
        public void draw(long vg, int x, int y, InputHandler input) {
            int first = Math.max(0, (int) (-scroll / ROW_H));
            int end = Math.min(items.size(), (int) Math.ceil((LIST_VIEW_H - scroll) / ROW_H));
            for (int index = first; index < end; index++) {
                float rowY = y + index * ROW_H;
                boolean hovered = input.isAreaHovered(x, rowY, RIGHT_W - 16, ROW_H);
                drawSong(vg, items.get(index), index, x, rowY, RIGHT_W - 12, ROW_H, hovered);
                if (hovered && input.isClicked()) controller.playIndex(index);
            }

            float footerY = y + items.size() * ROW_H;
            NanoVGHelper nvg = NanoVGHelper.INSTANCE;
            if (controller.getState() == MusicController.LoadState.ERROR || controller.getLoadMoreError() != null) {
                String failure = controller.getLoadMoreError();
                nvg.drawEllipsizedText(vg, failure == null ? "Could not load songs" : "Load failed: " + failure,
                        x + 8f, footerY + 26f, RIGHT_W - 120f, Colors.ERROR_600, 12f, Fonts.WQY);
                retry.draw(vg, x + RIGHT_W - 100f, footerY + 6f, input);
            } else if (controller.isLoadingMore()) {
                nvg.drawSpinner(vg, x + 16f, footerY + 22f, 6f, 1.75f);
                nvg.drawText(vg, "Loading more songs...", x + 32f, footerY + 26f, Colors.WHITE_50, 12f, Fonts.SEMIBOLD);
            } else if (!items.isEmpty()) {
                nvg.drawText(vg, controller.hasMore() ? "Scroll to load more" : "All songs loaded",
                        x + 8f, footerY + 26f, Colors.WHITE_50, 12f, Fonts.SEMIBOLD);
            }
        }
    }

    @Override
    public boolean isBase() {
        return true;
    }

    private static BasicButton iconButton(SVG icon, Runnable action) {
        BasicButton button = new BasicButton(36, BasicButton.SIZE_36, icon, ColorPalette.TERTIARY);
        button.setClickAction(action);
        return button;
    }

    private static String qrUrl(String key) {
        return "https://api.qrserver.com/v1/create-qr-code/?size=360x360&data="
                + java.net.URLEncoder.encode("https://music.163.com/login?codekey=" + key,
                        java.nio.charset.StandardCharsets.UTF_8);
    }

    private static String formatTime(long ms) {
        long seconds = Math.max(0L, ms / 1000L);
        return seconds >= 3600L ? seconds / 3600L + ":" + two((seconds % 3600L) / 60L) + ":" + two(seconds % 60L)
                : seconds / 60L + ":" + two(seconds % 60L);
    }

    private static String two(long value) {
        return value < 10L ? "0" + value : Long.toString(value);
    }
}
