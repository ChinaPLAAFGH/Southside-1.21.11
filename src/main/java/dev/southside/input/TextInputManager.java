package dev.southside.input;

import cc.polyfrost.oneconfig.internal.config.Preferences;
import cc.polyfrost.oneconfig.gui.OneConfigGui;
import com.mojang.blaze3d.platform.Window;
import com.sun.jna.Platform;
import dev.southside.Southside;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import org.joml.Vector3f;
import org.lwjgl.nanovg.NanoVG;

/**
 * Backport of 26.4 Snapshot 6's owner-based text input and caret area lifecycle.
 * GLFW still owns the window; WindowsTextInput supplies the native IME operations.
 */
public final class TextInputManager {
    public static final TextInputManager INSTANCE = new TextInputManager();
    private static final Identifier PREEDIT_BACKGROUND = Identifier.fromNamespaceAndPath("southside", "widget/preedit");

    private WindowsTextInput backend;
    private boolean initializationFailed;
    private boolean enabled;
    private boolean committingText;
    private TextInputTarget owner;
    private Screen screen;
    private PreeditText preedit;
    private long preeditStartedAt;
    private long frame;
    private long ownerFrame;
    private boolean password;
    private float caretLeft;
    private float caretTop;
    private float caretRight;
    private float caretBottom;
    private int areaLeft = Integer.MIN_VALUE;
    private int areaTop;
    private int areaRight;
    private int areaBottom;

    private TextInputManager() {
    }

    public void beginFrame() {
        frame++;
        Minecraft client = Minecraft.getInstance();
        boolean requested = Platform.isWindows() && Preferences.INSTANCE != null
                && Preferences.INSTANCE.imeSupport.getValue();
        if (requested && backend == null && !initializationFailed) {
            try {
                backend = new WindowsTextInput(client.getWindow().handle(), this);
            } catch (RuntimeException | LinkageError exception) {
                initializationFailed = true;
                Southside.LOGGER.warn("Could not initialize Windows text input; using GLFW input", exception);
            }
        }
        boolean available = requested && backend != null && backend.isAvailable();
        if (enabled != available) {
            if (!available) suspendTextInput();
            enabled = available;
            if (backend != null) {
                if (enabled) backend.manage();
                else backend.restore();
            }
        }
        if (screen != client.screen) stopTextInput();
        else if (!client.isWindowActive()) suspendTextInput();
    }

    public void endFrame() {
        if (owner != null && ownerFrame != frame) stopTextInput();
    }

    public void screenChanged() {
        if (screen != Minecraft.getInstance().screen) stopTextInput();
    }

    public void focus(TextInputTarget target) {
        Minecraft client = Minecraft.getInstance();
        if (!enabled || client.screen == null || !client.isWindowActive()) return;
        if (owner != target || screen != client.screen) {
            stopTextInput();
            owner = target;
            screen = client.screen;
            password = false;
            areaLeft = Integer.MIN_VALUE;
            backend.start();
        }
        ownerFrame = frame;
    }

    public void stopTextInput(TextInputTarget target) {
        if (owner == target) stopTextInput();
    }

    public void stopTextInput() {
        TextInputTarget previous = owner;
        suspendTextInput();
        if (previous != null) previous.releaseTextInputFocus();
    }

    public void suspendTextInput() {
        owner = null;
        screen = null;
        preedit = null;
        areaLeft = Integer.MIN_VALUE;
        if (backend != null) backend.stop();
    }

    public void close() {
        stopTextInput();
        enabled = false;
        if (backend != null) backend.close();
    }

    void commit(String text) {
        Minecraft client = Minecraft.getInstance();
        TextInputTarget target = owner;
        if (enabled && target != null && screen == client.screen && client.isWindowActive()
                && !text.isEmpty()) {
            // Native events are polled on the window/render thread. Do not queue a result
            // that could arrive after focus has moved to another control or screen.
            committingText = true;
            try {
                // Match 26.4's code-point dispatch, including each editor's length limits.
                text.codePoints().takeWhile(codePoint -> owner == target && screen == client.screen)
                        .forEach(codePoint -> {
                            if (screen instanceof OneConfigGui gui) {
                                // Preserve the option handlers that persist edits and refresh search.
                                gui.onCharTyped(codePoint, 0);
                            } else if (screen != null) {
                                // 走 Screen.charTyped，和 GLFW 字符事件一样派发；
                                // 直接 field.write() 会绕过创造物品栏等界面自己的 charTyped，搜索不会刷新
                                boolean handled = screen.charTyped(new net.minecraft.client.input.CharacterEvent(codePoint, 0));
                                // 界面没接住（焦点不在控件链上）时退回直接写入
                                if (!handled) target.commitText(Character.toString(codePoint));
                            } else {
                                target.commitText(Character.toString(codePoint));
                            }
                        });
            } finally {
                committingText = false;
            }
        }
    }

    public boolean isCommittingText() {
        return committingText;
    }

    void preedit(PreeditText text) {
        preedit = owner == null ? null : text;
        preeditStartedAt = Util.getMillis();
    }

    public boolean commitCodePoint(int codePoint) {
        if (!enabled || owner == null || codePoint <= Character.MAX_VALUE
                || !Character.isValidCodePoint(codePoint)
                || screen != Minecraft.getInstance().screen) return false;
        commit(Character.toString(codePoint));
        return true;
    }

    public void setGuiArea(TextInputTarget target, GuiGraphics context,
                           float left, float top, float right, float bottom) {
        focus(target);
        if (owner != target) return;
        org.joml.Vector2f from = context.pose().transformPosition(left, top, new org.joml.Vector2f());
        org.joml.Vector2f to = context.pose().transformPosition(right, bottom, new org.joml.Vector2f());
        Window window = Minecraft.getInstance().getWindow();
        float scale = (float) window.getGuiScale();
        setFramebufferArea(from.x * scale, from.y * scale, to.x * scale, to.y * scale, false);
    }

    public void setNanoVgArea(TextInputTarget target, long vg,
                              float left, float top, float right, float bottom, boolean password) {
        focus(target);
        if (owner != target) return;
        float[] transform = new float[6];
        NanoVG.nvgCurrentTransform(vg, transform);
        float x1 = transform[0] * left + transform[2] * top + transform[4];
        float y1 = transform[1] * left + transform[3] * top + transform[5];
        float x2 = transform[0] * right + transform[2] * bottom + transform[4];
        float y2 = transform[1] * right + transform[3] * bottom + transform[5];
        setFramebufferArea(x1, y1, x2, y2, password);
    }

    private void setFramebufferArea(float left, float top, float right, float bottom, boolean password) {
        Window window = Minecraft.getInstance().getWindow();
        float scale = (float) window.getGuiScale();
        caretLeft = Math.min(left, right) / scale;
        caretTop = Math.min(top, bottom) / scale;
        caretRight = Math.max(left, right) / scale;
        caretBottom = Math.max(top, bottom) / scale;
        this.password = password;
        if (preedit == null) updateNativeArea(caretLeft, caretTop, caretRight, caretBottom);
    }

    private void updateNativeArea(float left, float top, float right, float bottom) {
        Window window = Minecraft.getInstance().getWindow();
        // GUI -> framebuffer -> native client coordinates (also covers DPI scaling).
        float scaleX = (float) (window.getGuiScale() * window.getScreenWidth()
                / Math.max(1, window.getWidth()));
        float scaleY = (float) (window.getGuiScale() * window.getScreenHeight()
                / Math.max(1, window.getHeight()));
        int x = Math.round(left * scaleX);
        int y = Math.round(top * scaleY);
        int x2 = Math.max(x + 1, Math.round(right * scaleX));
        int y2 = Math.max(y + 1, Math.round(bottom * scaleY));
        if (x == areaLeft && y == areaTop && x2 == areaRight && y2 == areaBottom) return;
        areaLeft = x;
        areaTop = y;
        areaRight = x2;
        areaBottom = y2;
        backend.setArea(x, y, x2, y2);
    }

    public void renderPreedit(GuiGraphics context) {
        Minecraft client = Minecraft.getInstance();
        PreeditText composition = preedit;
        if (!enabled || composition == null || owner == null || ownerFrame != frame
                || screen != client.screen) return;
        Font font = client.font;
        String text = password ? "*".repeat(composition.text().length()) : composition.text();
        int availableWidth = Math.max(1, client.getWindow().getGuiScaledWidth() - 10);
        int textWidth = font.width(text);
        int boxWidth = Math.min(availableWidth, Math.max(1, textWidth));
        int height = font.lineHeight;
        int x = Math.max(5, Math.min(Math.round(caretLeft), client.getWindow().getGuiScaledWidth() - boxWidth - 5));
        int y = Math.round(caretBottom) + 4;
        if (y + height + 5 > client.getWindow().getGuiScaledHeight()) {
            y = Math.round(caretTop) - 4 - height;
        }
        y = Math.max(5, y);
        int caret = font.width(text.substring(0, composition.caret()));
        int offset = Math.max(0, caret - boxWidth + 1);
        context.nextStratum();
        context.pose().pushMatrix();
        context.blitSprite(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, PREEDIT_BACKGROUND,
                x - 5, y - 5, boxWidth + 10, height + 10);
        context.enableScissor(x, y - 1, x + boxWidth + 1, y + height + 2);
        if (composition.selectionEnd() > composition.selectionStart()) {
            int start = font.width(text.substring(0, composition.selectionStart())) - offset;
            int end = font.width(text.substring(0, composition.selectionEnd())) - offset;
            context.fill(x + start, y + height, x + end, y + height + 1, 0xFF000000);
        }
        context.drawString(font, text, x - offset, y, 0xFF000000, false);
        if ((Util.getMillis() - preeditStartedAt) / 300 % 2 == 0) {
            context.fill(x + caret - offset, y - 1, x + caret - offset + 1, y + height, 0xFF000000);
        }
        context.disableScissor();
        context.pose().popMatrix();
        updateNativeArea(x - 5, y - 5, x + boxWidth + 5, y + height + 5);
    }
}
