package dev.southside.netease;

import cc.polyfrost.oneconfig.gui.GuiNotifications;
import cc.polyfrost.oneconfig.gui.animations.Animation;
import cc.polyfrost.oneconfig.gui.animations.EaseOutExpo;
import cc.polyfrost.oneconfig.internal.assets.SVGs;
import cc.polyfrost.oneconfig.internal.config.Preferences;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import cc.polyfrost.oneconfig.renderer.scissor.ScissorHelper;
import cc.polyfrost.oneconfig.utils.InputHandler;
import cc.polyfrost.oneconfig.utils.color.ColorPalette;
import cc.polyfrost.oneconfig.utils.gui.BlurScreen;
import dev.southside.Southside;
import dev.southside.data.ServerEndpoint;
import dev.southside.input.TextInputManager;
import dev.southside.netease.ui.AccountListPage;
import dev.southside.netease.ui.AddAccountPage;
import dev.southside.netease.ui.InterceptorsPage;
import cc.polyfrost.oneconfig.gui.elements.BasicButton;
import dev.southside.netease.ui.NelPage;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.nanovg.NanoVG;

/** Hosts shared OneConfig pages and controls for the embedded Java SDK. */
public final class NelScreen extends Screen implements BlurScreen {
    public static final String DEFAULT_SERVER = "4661334467366178884";
    private final Screen parent;
    private final NelService service = NelService.getInstance();
    private final ScreenInput input = new ScreenInput();
    private final ArrayDeque<Runnable> actions = new ArrayDeque<>();
    private final AccountListPage accounts = new AccountListPage(this);
    private final InterceptorsPage interceptors = new InterceptorsPage(this);
    private final BasicButton accountsTab = new BasicButton(192, 36, "Accounts", BasicButton.ALIGNMENT_LEFT, ColorPalette.PRIMARY);
    private final BasicButton interceptorsTab = new BasicButton(192, 36, "Interceptors", BasicButton.ALIGNMENT_LEFT, ColorPalette.TERTIARY);
    private NelPage currentPage = accounts, previousPage;
    private Animation pageAnimation;
    private float scale = 1, originX, originY, alpha = 1, loadingAlpha;
    private String progress = "";
    private boolean busy, started, attached, stale;
    private long openedAt, operationGeneration;

    public NelScreen(Screen parent) {
        super(Component.literal("Open Codexus"));
        this.parent = parent;
        accountsTab.setClickAction(() -> defer(() -> { showPage(accounts); accounts.refreshAccounts(); }));
        interceptorsTab.setClickAction(() -> defer(() -> { showPage(interceptors); interceptors.refreshInterceptors(); }));
    }

    @Override protected void init() {
        attached = true;
        openedAt = System.nanoTime();
        if (!started || stale) {
            started = true;
            stale = false;
            currentPage = accounts;
            updateTabs();
            accounts.refreshAccounts();
        }
    }

    public void defer(Runnable action) { actions.addLast(action); }

    public void showPage(NelPage page) {
        if (currentPage == page) return;
        currentPage.finishUpAndClose();
        previousPage = currentPage;
        currentPage = page;
        TextInputManager.INSTANCE.stopTextInput();
        pageAnimation = new EaseOutExpo((int) (Preferences.INSTANCE.pageAnimationDuration.getValue().floatValue() * 1000), 224, 2128, false);
        updateTabs();
    }

    private void updateTabs() {
        accountsTab.setColorPalette(currentPage == interceptors ? ColorPalette.TERTIARY : ColorPalette.PRIMARY);
        interceptorsTab.setColorPalette(currentPage == interceptors ? ColorPalette.PRIMARY : ColorPalette.TERTIARY);
    }

    private void transform() {
        var window = minecraft.getWindow();
        var preferences = Preferences.INSTANCE;
        float width = window.getWidth(), height = window.getHeight();
        float guiScale = preferences.enableCustomScale.getValue() ? preferences.customScale.getValue().floatValue() : Math.min(width / 1920, height / 1080);
        if (guiScale < 1 && !preferences.enableCustomScale.getValue()) guiScale = Math.min(1, Math.min(width / 1280, height / 800));
        guiScale = Math.max(0.05F, (float) Math.floor(guiScale / 0.05F) * 0.05F);
        float time = preferences.animationTime.getValue().floatValue();
        float t = preferences.guiOpenAnimation.getValue() ? Math.clamp((System.nanoTime() - openedAt) / (time * 1_000_000_000F), 0, 1) : 1;
        float eased = t >= 1 ? 1 : 1 - (float) Math.pow(2, -10 * t);
        alpha = eased;
        scale = Math.max(0.01F, guiScale * (0.9F + 0.1F * eased));
        originX = (width - 1280 * scale) / 2;
        originY = (height - 800 * scale) / 2;
    }

    @Override public void render(GuiGraphics context, int mouseX, int mouseY, float delta) {
        // Screen.renderWithTooltipAndSubtitles already drew the background for this frame.
        transform();
        input.pointer(mouseX, mouseY);
        input.suppressed = busy;
        var renderer = NanoVGHelper.INSTANCE;
        renderer.setupAndDraw(false, vg -> {
            renderer.setAlpha(vg, alpha);
            NanoVG.nvgTranslate(vg, originX, originY);
            NanoVG.nvgScale(vg, scale, scale);
            renderer.drawDropShadow(vg, 0, 0, 1280, 800, 64, 0, 20);
            var scissors = ScissorHelper.INSTANCE;
            var left = scissors.scissor(vg, 0, 0, 224, 800);
            renderer.fillRoundedRect(vg, 0, 0, 244, 800, -233499113, 20);
            scissors.resetScissor(vg, left);
            var right = scissors.scissor(vg, 224, 0, 1056, 800);
            renderer.fillRoundedRect(vg, 204, 0, 1076, 800, -15395305, 20);
            scissors.resetScissor(vg, right);
            renderer.drawLine(vg, 224, 72, 1280, 72, 1, -14539994);
            renderer.drawLine(vg, 224, 0, 222, 800, 1, -14539994);
            renderer.drawSvg(vg, SVGs.SOUTHSIDE, 27, 18, 40, 40);
            renderer.drawText(vg, "SOUTHSIDE", 67, 34, -1, 16, Fonts.BOLD);
            renderer.drawText(vg, "Open Codexus", 67, 50, Integer.MAX_VALUE, 12, Fonts.REGULAR);
            renderer.drawText(vg, "NETEASE", 16, 106, Integer.MAX_VALUE, 12, Fonts.SEMIBOLD);
            accountsTab.draw(vg, 16, 116, input);
            interceptorsTab.draw(vg, 16, 152, input);
            drawPages(vg);
            drawLoading(vg);
            GuiNotifications.INSTANCE.draw(vg, 752, 792, input);
            scissors.clearScissors(vg);
            renderer.setAlpha(vg, 1);
        });
        input.released = false;
        while (!actions.isEmpty()) {
            Runnable action = actions.removeFirst();
            if (minecraft.screen == this && !busy) action.run();
        }
    }

    private void drawPages(long vg) {
        var scissors = ScissorHelper.INSTANCE;
        var clip = scissors.scissor(vg, 224, 72, 1056, 728);
        input.pageClip = true;
        if (previousPage != null && pageAnimation != null && Preferences.INSTANCE.showPageAnimations.getValue()) {
            float x = pageAnimation.get();
            input.suppressed = true;
            previousPage.scrollWithDraw(vg, (int) x, 72, input);
            currentPage.scrollWithDraw(vg, (int) (x - 1904), 72, input);
            if (pageAnimation.isFinished()) { previousPage = null; pageAnimation = null; }
        } else {
            previousPage = null;
            pageAnimation = null;
            currentPage.scrollWithDraw(vg, 224, 72, input);
        }
        input.suppressed = busy;
        input.pageClip = false;
        scissors.resetScissor(vg, clip);
    }

    private void drawLoading(long vg) {
        loadingAlpha += ((busy ? 1F : 0F) - loadingAlpha) * 0.15F;
        if (loadingAlpha < 0.01F) return;
        float eased = loadingAlpha < 0.5F ? 2 * loadingAlpha * loadingAlpha : 1 - (float) Math.pow(-2 * loadingAlpha + 2, 2) / 2;
        var renderer = NanoVGHelper.INSTANCE;
        float savedAlpha = renderer.getGlobalAlpha();
        renderer.setAlpha(vg, alpha * eased);
        NanoVG.nvgSave(vg);
        NanoVG.nvgTranslate(vg, 640, 35);
        NanoVG.nvgScale(vg, eased, eased);
        NanoVG.nvgTranslate(vg, -640, -35);
        renderer.fillRoundedRect(vg, 490, 10, 300, 50, ColorPalette.PRIMARY.getNormalColor(), 25);
        if (busy) renderer.drawSpinner(vg, 517.5F, 35, 12.5F, 3);
        renderer.drawCenteredText(vg, progress, 640, 35, -1, 18, Fonts.REGULAR);
        NanoVG.nvgRestore(vg);
        renderer.setAlpha(vg, savedAlpha);
    }

    public <T> void run(String message, NelService.Operation<T> operation, Consumer<T> success) {
        long generation = ++operationGeneration;
        await(generation, message, service.submit(operation, update -> minecraft.execute(() -> {
            if (generation == operationGeneration && attached && minecraft.screen == this && busy) progress = update;
        })), success, () -> run(message, operation, success));
    }

    private <T> void await(long generation, String message, CompletableFuture<T> future, Consumer<T> success, Runnable retry) {
        busy = true;
        progress = message;
        currentPage.finishUpAndClose();
        future.whenComplete((value, failure) -> minecraft.execute(() -> {
            if (generation != operationGeneration) return;
            busy = false;
            if (!attached || minecraft.screen != this) { stale = true; return; }
            if (failure != null) {
                Throwable cause = failure;
                while ((cause instanceof java.util.concurrent.CompletionException || cause instanceof java.util.concurrent.ExecutionException) && cause.getCause() != null) cause = cause.getCause();
                if (cause instanceof NelRuntime.AccountCaptchaRequiredException challenge && retry != null) {
                    var verification = new AddAccountPage(this, currentPage, challenge.accountId(), retry);
                    showPage(verification);
                    verification.requestCaptcha(challenge.sessionId());
                    return;
                }
                Southside.LOGGER.warn("NEL operation failed ({})", cause.getClass().getSimpleName());
                showError(cause.getMessage() == null ? cause.getClass().getSimpleName() : cause.getMessage());
            } else success.accept(value);
        }));
    }

    public void showError(String message) { GuiNotifications.INSTANCE.sendNotification(message, 8000F, SVGs.ERROR); }

    public void downloadCaptcha(String session, Consumer<byte[]> success) {
        await(++operationGeneration, "Loading captcha..", CompletableFuture.supplyAsync(() -> {
            try (HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build()) {
                URI uri = URI.create("https://ptlogin.4399.com/ptlogin/captcha.do?captchaId=" + URLEncoder.encode(session, StandardCharsets.UTF_8));
                var response = http.send(HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(15)).GET().build(), HttpResponse.BodyHandlers.ofByteArray());
                if (response.statusCode() != 200) throw new java.io.IOException("验证码服务器返回 " + response.statusCode());
                return response.body();
            } catch (Exception exception) { throw new java.util.concurrent.CompletionException(exception); }
        }), success, null);
    }

    public void connect(ServerEndpoint endpoint) {
        ServerAddress address = ServerAddress.parseString(endpoint.address());
        if (!ServerAddress.isValidAddress(endpoint.address()) || address.getPort() < 1 || address.getPort() > 65535) {
            showError("内置连接地址无效，请关闭该拦截器后重新进服");
            return;
        }
        ServerData server = new ServerData("NEL", endpoint.address(), ServerData.Type.OTHER);
        ConnectScreen.startConnecting(this, minecraft, address, server, false, null);
    }

    @Override
    public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) { return mouseClicked(event.x(), event.y(), event.button()); }

    public boolean mouseClicked(double x, double y, int button) {
        input.pointer(x, y);
        if (!busy && pageAnimation == null) currentPage.onMouseClicked(x, y, button);
        return true;
    }
    @Override
    public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) { return mouseReleased(event.x(), event.y(), event.button()); }

    public boolean mouseReleased(double x, double y, int button) {
        input.pointer(x, y);
        if (button == 0) input.released = true;
        if (!busy && pageAnimation == null) currentPage.onMouseReleased(x, y, button);
        return true;
    }
    @Override public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        input.pointer(x, y);
        if (!busy && pageAnimation == null && input.mouseX() >= 224) input.addScroll(vertical * 40);
        return true;
    }
    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyEvent event) { return keyPressed(event.key(), event.scancode(), event.modifiers()); }

    public boolean keyPressed(int key, int scan, int modifiers) {
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            if (!currentPage.onEscape()) onClose();
            return true;
        }
        if (!busy) currentPage.onKeyPressed(key);
        return true;
    }
    @Override
    public boolean charTyped(net.minecraft.client.input.CharacterEvent event) { return charTyped((char) event.codepoint(), event.modifiers()); }

    public boolean charTyped(char c, int modifiers) { if (!busy) currentPage.onCharTyped(c); return true; }
    @Override public boolean isPauseScreen() { return false; }
    @Override public boolean hasBackgroundBlur() { return Preferences.INSTANCE.enableBlur.getValue(); }
    @Override public void removed() {
        attached = false;
        stale |= busy;
        actions.clear();
        input.released = false;
        currentPage.finishUpAndClose();
        if (previousPage != null) previousPage.finishUpAndClose();
        previousPage = null;
        TextInputManager.INSTANCE.stopTextInput();
    }
    @Override public void onClose() { minecraft.setScreen(parent); }

    private final class ScreenInput extends InputHandler {
        private float x, y;
        private boolean released, suppressed, pageClip;
        void pointer(double guiX, double guiY) {
            double guiScale = minecraft.getWindow().getGuiScale();
            x = (float) ((guiX * guiScale - originX) / scale);
            y = (float) ((guiY * guiScale - originY) / scale);
        }
        @Override public float mouseX() { return x; }
        @Override public float mouseY() { return y; }
        @Override public boolean isAreaHovered(float left, float top, float width, float height, boolean ignoreBlock) {
            return !suppressed && (!pageClip || (x >= 224 && x < 1280 && y >= 72 && y < 800))
                    && super.isAreaHovered(left, top, width, height, ignoreBlock);
        }
        @Override public boolean isClicked(boolean ignoreBlock) {
            return released && !suppressed && super.isAreaHovered(x - 1, y - 1, 2, 2, ignoreBlock);
        }
    }
}
