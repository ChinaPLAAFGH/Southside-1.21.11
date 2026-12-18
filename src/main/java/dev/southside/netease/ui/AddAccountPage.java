package dev.southside.netease.ui;

import cc.polyfrost.oneconfig.gui.elements.BasicButton;
import cc.polyfrost.oneconfig.gui.elements.text.TextInputField;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import cc.polyfrost.oneconfig.utils.InputHandler;
import cc.polyfrost.oneconfig.utils.color.ColorPalette;
import dev.southside.netease.NelScreen;
import java.nio.ByteBuffer;
import org.lwjgl.nanovg.NanoVG;
import org.lwjgl.nanovg.NVGPaint;
import org.lwjgl.system.MemoryUtil;

/** Shared OneConfig form controls connected to the embedded SDK. */
public final class AddAccountPage extends NelPage {
    private final NelPage parent;
    private final String savedAccountId;
    private final Runnable authenticated;
    private final BasicButton addButton;
    private final BasicButton cancelButton;
    private final TextInputField accountField = new TextInputField(300, 48, "Account / Cookie", false, false);
    private final TextInputField passwordField = new TextInputField(300, 48, "Password", false, true);
    private final TextInputField captchaField = new TextInputField(300, 48, "Captcha code", false, false);
    private String captchaId;
    private byte[] captchaBytes;
    private int captchaImage;
    private long imageContext;

    public AddAccountPage(NelScreen screen, AccountListPage parent) {
        this(screen, parent, null, parent::refreshAccounts);
    }

    public AddAccountPage(NelScreen screen, NelPage parent, String savedAccountId, Runnable authenticated) {
        super(screen, savedAccountId == null ? "AddAccount" : "VerifyAccount");
        this.parent = parent;
        this.savedAccountId = savedAccountId;
        this.authenticated = authenticated;
        accountField.setFontSize(16);
        passwordField.setFontSize(16);
        captchaField.setFontSize(16);
        addButton = button(100, BasicButton.SIZE_40, savedAccountId == null ? "Add" : "Verify", this::submitAccount);
        cancelButton = button(100, BasicButton.SIZE_40, "Cancel", () -> screen.showPage(parent));
        cancelButton.setColorPalette(ColorPalette.SECONDARY);
    }

    @Override public void draw(long vg, int x, int y, InputHandler input) {
        var renderer = NanoVGHelper.INSTANCE;
        float centerX = x + 528F - 70F;
        float titleY = y + 130F;
        renderer.drawCenteredText(vg, savedAccountId == null ? "Add Account" : "Verify Account", centerX, titleY, -1, 32, Fonts.BOLD);
        float fieldX = centerX - accountField.getWidth() / 2F;
        float fieldY = titleY + 60F;
        if (savedAccountId == null) {
            accountField.draw(vg, fieldX, fieldY, input);
            fieldY += accountField.getHeight() + 20F;
            passwordField.draw(vg, fieldX, fieldY, input);
            fieldY += passwordField.getHeight() + 20F;
        }
        if (captchaId != null) {
            captchaField.draw(vg, fieldX, fieldY, input);
            fieldY += captchaField.getHeight() + 20F;
        }
        float buttonsY = fieldY;
        float rightX = centerX + accountField.getWidth() / 2F;
        cancelButton.draw(vg, rightX - cancelButton.getWidth(), buttonsY, input);
        addButton.draw(vg, rightX - cancelButton.getWidth() - addButton.getWidth() - 10F, buttonsY, input);
        if (captchaId != null && captchaBytes != null) {
            drawCaptcha(vg, rightX - cancelButton.getWidth() - addButton.getWidth() - 10F, buttonsY + 50F);
        }
    }

    private void submitAccount() {
        String account = accountField.getInput().trim(), password = passwordField.getInput();
        String session = captchaId, captcha = captchaField.getInput().trim();
        if (savedAccountId == null && account.isEmpty()) { screen.showError("请输入Cookie或有效账号"); return; }
        if (session != null && captcha.isEmpty()) { screen.showError("请输入验证码"); return; }
        screen.run("Requesting..", runtime -> {
            if (savedAccountId != null) return runtime.completeAccountLogin(savedAccountId, session, captcha);
            if (password.isEmpty()) { runtime.loginWithCookie(account); return ""; }
            return runtime.login4399(account, password, session, captcha);
        }, result -> {
            if (result.isEmpty()) {
                accountField.setInput("");
                passwordField.setInput("");
                captchaField.setInput("");
                captchaId = null;
                captchaBytes = null;
                releaseImage();
                screen.showPage(parent);
                authenticated.run();
            } else requestCaptcha(result);
        });
    }

    public void requestCaptcha(String session) {
        captchaId = session;
        captchaField.setInput("");
        releaseImage();
        captchaBytes = null;
        screen.downloadCaptcha(session, bytes -> { releaseImage(); captchaBytes = bytes; });
    }

    private void drawCaptcha(long vg, float x, float y) {
        if (captchaImage == 0) {
            ByteBuffer buffer = MemoryUtil.memAlloc(captchaBytes.length);
            try { buffer.put(captchaBytes).flip(); captchaImage = NanoVG.nvgCreateImageMem(vg, 0, buffer); imageContext = vg; }
            finally { MemoryUtil.memFree(buffer); }
        }
        if (captchaImage == 0) return;
        try (NVGPaint paint = NVGPaint.calloc()) {
            NanoVG.nvgImagePattern(vg, x, y, 100, 100, 0, captchaImage, 1, paint);
            NanoVG.nvgBeginPath(vg);
            NanoVG.nvgRect(vg, x, y, 100, 100);
            NanoVG.nvgFillPaint(vg, paint);
            NanoVG.nvgFill(vg);
        }
    }

    private void releaseImage() { if (captchaImage != 0) NanoVG.nvgDeleteImage(imageContext, captchaImage); captchaImage = 0; }

    @Override public void onKeyPressed(int key) {
        if (savedAccountId == null) { accountField.keyPressed(key); passwordField.keyPressed(key); }
        if (captchaId != null) captchaField.keyPressed(key);
    }
    @Override public void onCharTyped(int c) {
        if (savedAccountId == null) { accountField.charTyped(c); passwordField.charTyped(c); }
        if (captchaId != null) captchaField.charTyped(c);
    }
    @Override public void onMouseClicked(double x, double y, int button) {
        if (savedAccountId == null) { accountField.onClick(button); passwordField.onClick(button); }
        if (captchaId != null) captchaField.onClick(button);
    }
    @Override public void onMouseReleased(double x, double y, int button) {
        if (savedAccountId == null) { accountField.onMouseReleased(button); passwordField.onMouseReleased(button); }
        if (captchaId != null) captchaField.onMouseReleased(button);
    }
    @Override public boolean onEscape() { return accountField.onEscape() | passwordField.onEscape() | captchaField.onEscape(); }
    @Override public void finishUpAndClose() {
        super.finishUpAndClose();
        accountField.setToggled(false); passwordField.setToggled(false); captchaField.setToggled(false);
        accountField.onClose(); passwordField.onClose(); captchaField.onClose();
        releaseImage();
    }
}
