/*
 * This file is part of OneConfig.
 * OneConfig - Next Generation Config Library for Minecraft: Java Edition
 * Copyright (C) 2021~2023 Polyfrost.
 *   <https://polyfrost.cc> <https://github.com/Polyfrost/>
 *
 * DO NOT ALTER OR REMOVE COPYRIGHT NOTICES OR THIS FILE HEADER.
 *
 *   OneConfig is licensed under the terms of version 3 of the GNU Lesser
 * General Public License as published by the Free Software Foundation, AND
 * under the Additional Terms Applicable to OneConfig, as published by Polyfrost,
 * either version 1.0 of the Additional Terms, or (at your option) any later
 * version.
 *
 *   This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * Lesser General Public License for more details.
 *
 *   You should have received a copy of the GNU Lesser General Public
 * License.  If not, see <https://www.gnu.org/licenses/>. You should
 * have also received a copy of the Additional Terms Applicable
 * to OneConfig, as published by Polyfrost. If not, see
 * <https://polyfrost.cc/legal/oneconfig/additional-terms>
 */

package cc.polyfrost.oneconfig.gui;

import cc.polyfrost.oneconfig.config.core.OneColor;
import cc.polyfrost.oneconfig.config.elements.BasicOption;
import cc.polyfrost.oneconfig.config.elements.OptionCategory;
import cc.polyfrost.oneconfig.config.elements.OptionPage;
import cc.polyfrost.oneconfig.config.elements.OptionSubcategory;
import cc.polyfrost.oneconfig.gui.animations.Animation;
import cc.polyfrost.oneconfig.gui.animations.DummyAnimation;
import cc.polyfrost.oneconfig.gui.animations.EaseInBack;
import cc.polyfrost.oneconfig.gui.animations.EaseOutExpo;
import cc.polyfrost.oneconfig.gui.elements.BasicElement;
import cc.polyfrost.oneconfig.gui.elements.ColorSelector;
import cc.polyfrost.oneconfig.gui.elements.IFocusable;
import cc.polyfrost.oneconfig.gui.elements.config.ConfigKeyBind;
import cc.polyfrost.oneconfig.gui.elements.text.TextInputField;
import cc.polyfrost.oneconfig.gui.pages.ModConfigPage;
import cc.polyfrost.oneconfig.gui.pages.ModsPage;
import cc.polyfrost.oneconfig.gui.pages.Page;
import cc.polyfrost.oneconfig.internal.assets.Colors;
import cc.polyfrost.oneconfig.internal.assets.SVGs;
import cc.polyfrost.oneconfig.internal.config.Preferences;
import cc.polyfrost.oneconfig.internal.config.core.ConfigCore;
import cc.polyfrost.oneconfig.internal.renderer.NanoVGHelperImpl;
import cc.polyfrost.oneconfig.libs.universal.UResolution;
import cc.polyfrost.oneconfig.platform.Platform;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import cc.polyfrost.oneconfig.renderer.scissor.Scissor;
import cc.polyfrost.oneconfig.renderer.scissor.ScissorHelper;
import cc.polyfrost.oneconfig.utils.InputHandler;
import cc.polyfrost.oneconfig.utils.MathUtils;
import cc.polyfrost.oneconfig.utils.color.ColorPalette;
import cc.polyfrost.oneconfig.utils.gui.GuiUtils;
import cc.polyfrost.oneconfig.utils.gui.OneUIScreen;
import cc.polyfrost.oneconfig.events.EventManager;
import dev.southside.event.Stage;
import dev.southside.input.TextInputManager;
import cc.polyfrost.oneconfig.events.event.RenderEvent;
import dev.southside.orbit.EventHandler;
import org.jetbrains.annotations.NotNull;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;

public class OneConfigGui extends OneUIScreen {
    private static final InputHandler DUMMY_HANDLER = new InputHandler();
    public static OneConfigGui INSTANCE;

    private final SideBar sideBar = new SideBar();
    private final TextInputField textInputField = new TextInputField(248, 40, "Search...", false, false, SVGs.SEARCH_SM, 12);
    private final ArrayList<Page> previousPages = new ArrayList<>();
    private final ArrayList<Page> nextPages = new ArrayList<>();
    private final BasicElement backArrow = new BasicElement(40, 40, ColorPalette.TERTIARY, true);
    private final BasicElement forwardArrow = new BasicElement(40, 40, ColorPalette.TERTIARY, true);
    public ColorSelector currentColorSelector;
    private ConfigKeyBind recordingKeyBind;
    private Scissor keyBindInputBlock;
    private boolean consumeEscapeUntilRelease;
    protected Page currentPage;
    protected Page prevPage;
    private Animation pageAnimation;

    private long lastClosedTime = -1;
    private boolean openingPagePending = true;
    private boolean screenOpen;

    private Animation containerAnimation = new DummyAnimation(0);
    public boolean isClosed = true;
    private boolean shouldDisplayHud = false;
    public float transparencyFactor = 0f;
    public float animationScaleFactor = 0f;
    /**
     * Used for global transparency animation in {@link NanoVGHelperImpl#setAlpha(long, float)}
     */
    private boolean isDrawing;

    public OneConfigGui() {
        if (INSTANCE != null)
            EventManager.INSTANCE.unregister(INSTANCE);
        INSTANCE = this;

        EventManager.INSTANCE.register(INSTANCE);
    }

    public OneConfigGui(Page page) {
        this();
        this.currentPage = page;
    }

    @Override
    public void initScreen(int width, int height) {
        super.initScreen(width, height);
        if (!screenOpen) {
            screenOpen = true;
            ConfigCore.saveAll();
        }
        if (currentPage == null) {
            currentPage = new ModsPage(0);
            currentPage.parents.add(currentPage);
        }

        if (openingPagePending) {
            handleOpeningPage();
            openingPagePending = false;
        }

        if (Preferences.INSTANCE.guiOpenAnimation.getValue()) {
            shouldDisplayHud = false;
        }
    }

    private void handleOpeningPage() {
        boolean instant = !Preferences.INSTANCE.showPageAnimationOnOpen.getValue();
        // Reopen module navigation at its category, including nested configuration pages.
        if (!currentPage.parents.isEmpty() && currentPage.parents.get(0) instanceof ModsPage categoryPage) {
            previousPages.clear();
            nextPages.clear();
            openPage(categoryPage, false, instant);
            return;
        }
        switch (Preferences.INSTANCE.openingBehavior.getValue()) {
            case 0:
                if (currentPage instanceof ModsPage) {
                    break;
                }
                previousPages.clear();
                openPage(new ModsPage(0), false, instant);
                break;
            case 1:
                OptionPage preferencesPage = Preferences.getInstance().mod.defaultPage;
                if (currentPage instanceof ModConfigPage) {
                    ModConfigPage modConfigPage = (ModConfigPage) currentPage;
                    if (modConfigPage.getPage() == preferencesPage) {
                        break;
                    }
                }
                previousPages.clear();
                openPage(
                        new ModConfigPage(
                                Preferences.getInstance().mod.defaultPage,
                                true
                        ),
                        false,
                        instant
                );
                break;
            case 2:
                break;
            case 3:
                if (currentPage instanceof ModsPage) {
                    break;
                }

                long current = System.currentTimeMillis();
                long diff = current - lastClosedTime;
                if (lastClosedTime == -1)
                    break;
                if (diff <= Preferences.INSTANCE.timeUntilReset.getValue().longValue() * 1000L) {
                    break;
                }
                previousPages.clear();
                openPage(new ModsPage(0), false, instant);
                break;
        }
    }

    @Override
    public void draw(long vg, InputHandler inputHandler) {
        this.isDrawing = true;
        try {
            drawContents(vg, inputHandler);
        } catch (RuntimeException exception) {
            // A failed page must not leave modal input blocks or a closing animation active.
            cancelKeyBindRecording();
            if (inputHandler != null) inputHandler.stopBlockingInput();
            prevPage = null;
            pageAnimation = null;
            shouldDisplayHud = false;
            throw exception;
        } finally {
            isDrawing = false;
            ScissorHelper.INSTANCE.clearScissors(vg);
            NanoVGHelper.INSTANCE.resetTransform(vg);
        }
    }

    private void drawContents(long vg, InputHandler inputHandler) {
        final NanoVGHelper nanoVGHelper = NanoVGHelper.INSTANCE;
        final ScissorHelper scissorHelper = ScissorHelper.INSTANCE;

        boolean renderedInHud = (inputHandler == null);
        if (Preferences.INSTANCE.guiOpenAnimation.getValue()) {
            int animationTime = (int) (Preferences.INSTANCE.animationTime.getValue().floatValue() * 1000);
            if (renderedInHud && Preferences.INSTANCE.guiClosingAnimation.getValue() && shouldDisplayHud) {
                if (containerAnimation.getEnd() != 0) {
                    switch (Preferences.INSTANCE.animationType.getValue()) {
                        case 0:
                            containerAnimation = new EaseOutExpo(animationTime, MathUtils.clamp(animationScaleFactor - 0.9f, 0f, 0.1f), 0, false);
                            break;
                        case 1:
                            containerAnimation = new EaseInBack(animationTime, MathUtils.clamp(animationScaleFactor, 0f, 1f), 0, false);
                            break;
                    }
                }
            } else if (!renderedInHud && isClosed) {
                // If we are switching animations, aka if the previous one is already finished
                boolean forceFinished = containerAnimation.isFinished() && containerAnimation.getEnd() != 0;
                switch (Preferences.INSTANCE.animationType.getValue()) {
                    case 0:
                        containerAnimation = new EaseOutExpo(animationTime, MathUtils.clamp(forceFinished ? 0.1f : (animationScaleFactor - 0.9f), 0, 0.1f), 0.1f, false);
                        break;
                    case 1:
                        containerAnimation = new EaseOutExpo(animationTime, MathUtils.clamp(forceFinished ? 1 : animationScaleFactor, 0, 1), 1, false);
                        break;
                }
                isClosed = false;
            }
        }

        float animationValue = Math.max(0, Preferences.INSTANCE.guiOpenAnimation.getValue() ? containerAnimation.get() : 1);
        switch (Preferences.INSTANCE.animationType.getValue()) {
            case 0:
                animationScaleFactor = MathUtils.clamp(.9f + animationValue, .9f, 1f);
                transparencyFactor = MathUtils.clamp(animationValue * 10f, 0, 1);
                break;
            case 1:
                animationScaleFactor = transparencyFactor = animationValue;
                break;
        }

        nanoVGHelper.setAlpha(vg, transparencyFactor);

        if (inputHandler == null) {
            inputHandler = DUMMY_HANDLER;
        }

        float scale = getScaleFactor() * animationScaleFactor;
        int x = (int) ((UResolution.getWindowWidth() - 1280 * scale) / 2f / scale);
        int y = (int) ((UResolution.getWindowHeight() - 800 * scale) / 2f / scale);
        nanoVGHelper.scale(vg, scale, scale);
        inputHandler.scale(scale, scale);

        nanoVGHelper.drawDropShadow(vg, x, y, 1280, 800, 64, 0, 20);

        Scissor mainPanel = scissorHelper.scissor(vg, x, y, 224, 800);
        nanoVGHelper.drawRoundedRect(vg, x, y, 244, 800, Colors.GRAY_800_95, 20f);
        scissorHelper.resetScissor(vg, mainPanel);

        Scissor contentPanel = scissorHelper.scissor(vg, x + 224, y, 1056, 800);
        nanoVGHelper.drawRoundedRect(vg, x + 224 - 20, y, 1056 + 20, 800, Colors.GRAY_800, 20f);
        scissorHelper.resetScissor(vg, contentPanel);

        nanoVGHelper.drawLine(vg, x + 224, y + 72, x + 1280, y + 72, 1, Colors.GRAY_700);
        nanoVGHelper.drawLine(vg, x + 224, y, x + 222, y + 800, 1, Colors.GRAY_700);

        nanoVGHelper.drawSvg(vg, SVGs.SOUTHSIDE, x + 27f, y + 18f,  40f, 40f);
        nanoVGHelper.drawText(vg, "SOUTHSIDE", x + 67f, y + 40f, Colors.WHITE, 15, Fonts.BOLD);

        textInputField.draw(vg, x + 1020, y + 16, inputHandler);
        sideBar.draw(vg, x, y, inputHandler);
        backArrow.update(x + 240, y + 16, inputHandler);
        forwardArrow.update(x + 280, y + 16, inputHandler);

        if (previousPages.size() == 0) {
            backArrow.disable(true);
            nanoVGHelper.setAlpha(vg, 0.5f);
        } else {
            backArrow.disable(false);
            if (!backArrow.isHovered() || Platform.getMousePlatform().isButtonDown(0))
                nanoVGHelper.setAlpha(vg, 0.8f);
        }
        nanoVGHelper.drawSvg(vg, SVGs.ARROW_LEFT, x + 250, y + 26, 20, 20, backArrow.currentColor);
        nanoVGHelper.setAlpha(vg, 1f);
        if (nextPages.size() == 0) {
            forwardArrow.disable(true);
            nanoVGHelper.setAlpha(vg, 0.5f);
        } else {
            forwardArrow.disable(false);
            if (!forwardArrow.isHovered() || Platform.getMousePlatform().isButtonDown(0))
                nanoVGHelper.setAlpha(vg, 0.8f);
        }
        nanoVGHelper.drawSvg(vg, SVGs.ARROW_RIGHT, x + 290, y + 26, 20, 20, forwardArrow.currentColor);
        nanoVGHelper.setAlpha(vg, 1f);

        handleHistoryMovement(backArrow.isClicked(), forwardArrow.isClicked());

        scissorHelper.scissor(vg, x + 224, y + 72, 1056, 728);
        Scissor blockedClicks = inputHandler.blockInputArea(x, y, 224, 728);
        if (prevPage != null && pageAnimation != null) {
            float pageProgress = pageAnimation.get(GuiUtils.getDeltaTime());
            if (!pageAnimation.isReversed()) {
                prevPage.scrollWithDraw(vg, (int) (x + pageProgress), y + 72, inputHandler);
                currentPage.scrollWithDraw(vg, (int) (x - 1904 + pageProgress), y + 72, inputHandler);
            } else {
                prevPage.scrollWithDraw(vg, (int) (x - 1904 + pageProgress), y + 72, inputHandler);
                currentPage.scrollWithDraw(vg, (int) (x + pageProgress), y + 72, inputHandler);
            }
            if (pageAnimation.isFinished()) {
                prevPage = null;
            }
        } else {
            currentPage.scrollWithDraw(vg, x + 224, y + 72, inputHandler);
        }
        scissorHelper.clearScissors(vg);
        inputHandler.stopBlock(blockedClicks);

        float breadcrumbX = x + 336;
        for (int i = 0; i < currentPage.parents.size(); i++) {
            String title = currentPage.parents.get(i).getTitle();
            float width = nanoVGHelper.getTextWidth(vg, title, 24f, Fonts.SEMIBOLD);
            boolean hovered = inputHandler.isAreaHovered((int) breadcrumbX, y + 24, (int) width, 36);
            int color = Colors.WHITE_60;
            if (i == currentPage.parents.size() - 1) color = Colors.WHITE;
            else if (hovered && !Platform.getMousePlatform().isButtonDown(0)) color = Colors.WHITE_80;
            nanoVGHelper.drawText(vg, title, breadcrumbX, y + 38, color, 24f, Fonts.SEMIBOLD);
            if (i != 0)
                nanoVGHelper.drawSvg(vg, SVGs.CARET_RIGHT, breadcrumbX - 28, y + 25, 24, 24, color);
            if (hovered && inputHandler.isClicked()) openPage(currentPage.parents.get(i));
            breadcrumbX += width + 32;
        }

        if (currentColorSelector != null) {
            currentColorSelector.draw(vg);
        }
        GuiNotifications.INSTANCE.draw(vg, x + 224 + 528, y + 720 + 72, inputHandler);
    }

    public boolean startKeyBindRecording(ConfigKeyBind keyBind) {
        if (!screenOpen || recordingKeyBind != null) return false;
        keyBindInputBlock = getInputHandler().blockAllInput();
        recordingKeyBind = keyBind;
        return true;
    }

    public void finishKeyBindRecording(ConfigKeyBind keyBind) {
        if (recordingKeyBind != keyBind) return;
        getInputHandler().stopBlock(keyBindInputBlock);
        keyBindInputBlock = null;
        recordingKeyBind = null;
    }

    private void cancelKeyBindRecording() {
        if (recordingKeyBind != null) recordingKeyBind.finishUpAndClose();
    }

    @Override
    public void onCharTyped(int codePoint, int modifiers) {
        if (recordingKeyBind != null) return;
        try {
            super.onCharTyped(codePoint, modifiers);

            this.textInputField.charTyped(codePoint);
            if (this.currentColorSelector != null) {
                this.currentColorSelector.charTyped(codePoint);
            }

            this.currentPage.onCharTyped(codePoint);
        } catch (Exception exception) {
            exception.printStackTrace();
        }
    }

    @Override
    public void onKeyPressed(int keyCode, int scanCode, int modifiers) {
        try {
            boolean escape = keyCode == GLFW.GLFW_KEY_ESCAPE;
            if (escape && consumeEscapeUntilRelease) return;
            if (recordingKeyBind != null) {
                consumeEscapeUntilRelease = escape;
                recordingKeyBind.onKeyPressed(keyCode);
                return;
            }
            if (escape && (textInputField.onEscape() || currentPage != null && currentPage.onEscape())) {
                return;
            }
            super.onKeyPressed(keyCode, scanCode, modifiers);
            if (escape) return;

            this.textInputField.keyPressed(keyCode);
            if (this.currentColorSelector != null) {
                this.currentColorSelector.keyPressed(keyCode);
            }

            this.currentPage.onKeyPressed(keyCode);
            if (this.textInputField.isToggled()) {
                return;
            }

            if (this.currentPage instanceof ModConfigPage configPage) {
                OptionCategory category = configPage.getPage().categories.get(configPage.getSelectedCategory());
                if (category != null) {
                    for (OptionSubcategory subcategory : category.subcategories) {
                        for (BasicOption option : subcategory.options) {
                            if (option.isEnabled() && option instanceof IFocusable focusable && focusable.hasFocus()) {
                                return;
                            }
                        }
                    }
                }
            }

            if (!TextInputField.isAnySelected()) {
                this.handleHistoryMovement(keyCode == GLFW.GLFW_KEY_LEFT, keyCode == GLFW.GLFW_KEY_RIGHT);
            }
        } catch (Exception exception) {
            exception.printStackTrace();
        }
    }

    @Override
    public void onKeyReleased(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) consumeEscapeUntilRelease = false;
    }

    @Override
    public void onMouseClicked(double mouseX, double mouseY, int button) {
        try {
            super.onMouseClicked(mouseX, mouseY, button);
            this.textInputField.onClick(button);
            if (this.currentColorSelector != null) {
                this.currentColorSelector.onMouseClicked(button);
            }
            this.currentPage.onMouseClicked(mouseX, mouseY, button);
        } catch (Exception exception) {
            exception.printStackTrace();
        }
    }

    @Override
    public void onMouseReleased(double mouseX, double mouseY, int button) {
        try {
            super.onMouseReleased(mouseX, mouseY, button);
            this.textInputField.onMouseReleased(button);
            if (this.currentColorSelector != null) {
                this.currentColorSelector.onMouseReleased(button);
            }
            this.currentPage.onMouseReleased(mouseX, mouseY, button);
        } catch (Exception exception) {
            exception.printStackTrace();
        }
    }

    private void handleHistoryMovement(boolean back, boolean forward) {
        if (back && forward) return;

        try {
            if (back && previousPages.size() > 0) {
                nextPages.add(0, currentPage);
                openPage(previousPages.get(0), false);
                previousPages.remove(0);
            }
            if (forward && nextPages.size() > 0) {
                previousPages.add(0, currentPage);
                openPage(nextPages.get(0), new EaseOutExpo((int) (Preferences.INSTANCE.pageAnimationDuration.getValue().floatValue() * 1000), 224, 2128, true), false);
                nextPages.remove(0);
            }
        } catch (Throwable ignored) {
        }
    }

    public void openPage(@NotNull Page page) {
        openPage(page, true);
    }

    public void openPage(@NotNull Page page, boolean addToPrevious) {
        openPage(page, new EaseOutExpo((int) (Preferences.INSTANCE.pageAnimationDuration.getValue().floatValue() * 1000), 224, 2128, false), addToPrevious);
    }

    private void openPage(@NotNull Page page, boolean addToPrevious, boolean instant) {
        if (instant) {
            openPageInstant(page, addToPrevious);
        } else {
            openPage(page, addToPrevious);
        }
    }

    private void openPageInstant(@NotNull Page page, boolean addToPrevious) {
        openPage(page, new DummyAnimation(2128), addToPrevious);
    }

    public void openPage(@NotNull Page page, Animation animation, boolean addToPrevious) {
        if (!Preferences.INSTANCE.showPageAnimations.getValue()) {
            animation = new DummyAnimation(animation.getEnd());
        }

        if (page == currentPage) return;
        cancelKeyBindRecording();
        currentPage.finishUpAndClose();
        TextInputManager.INSTANCE.stopTextInput();
        textInputField.setInput("");
        if (page.parents.size() == 0) {
            page.parents.addAll(currentPage.parents);
            if (!page.isBase()) {
                boolean alreadyInParents = false;
                for (int i = 0; i < page.parents.size(); i++) {
                    Page parent = page.parents.get(i);
                    if (parent == page) {
                        alreadyInParents = true;
                        page.parents.subList(i + 1, page.parents.size()).clear();
                        break;
                    }
                }
                if (!alreadyInParents) page.parents.add(page);
            } else {
                page.parents.clear();
                page.parents.add(page);
            }
        }
        sideBar.pageOpened(page.parents.get(0).getTitle(), animation instanceof DummyAnimation);
        if (addToPrevious) {
            previousPages.add(0, currentPage);
            nextPages.clear();
        }
        if (prevPage == null) {
            prevPage = currentPage;
        }
        currentPage = page;
        this.pageAnimation = animation;
    }

    /**
     * initialize a new ColorSelector and add it to the draw script. This method is used to make sure it is always rendered on top.
     * <p>
     * Correct usage: <code>OneConfigGui.INSTANCE.initColorSelector(new ColorSelector(color, inputUtils.mouseX(), inputUtils.mouseY()));</code>
     */
    public void initColorSelector(ColorSelector colorSelector) {
        if (currentColorSelector != null) closeColorSelector();
        currentColorSelector = colorSelector;
    }

    /**
     * Close the current color selector and return the color it had when it closed.
     */
    @SuppressWarnings("UnusedReturnValue")
    public OneColor closeColorSelector() {
        if (currentColorSelector == null) return null;
        currentColorSelector.onClose();
        OneColor color = currentColorSelector.getColor();
        currentColorSelector = null;
        return color;
    }

    public OneColor getColor() {
        if (currentColorSelector == null) return null;
        return currentColorSelector.getColor();
    }

    public static float getScaleFactor() {
        float scale = Preferences.INSTANCE.enableCustomScale.getValue() ? Preferences.INSTANCE.customScale.getValue().floatValue() : Math.min(UResolution.getWindowWidth() / 1920f, UResolution.getWindowHeight() / 1080f);
        if (scale < 1 && !Preferences.INSTANCE.enableCustomScale.getValue())
            scale = Math.min(Math.min(1f, UResolution.getWindowWidth() / 1280f), Math.min(1f, UResolution.getWindowHeight() / 800f));
        return (float) (Math.floor(scale / 0.05f) * 0.05f);
    }

    public static float getNotificationScaleFactor() {
        float scale = Preferences.INSTANCE.enableCustomNotificationScale.getValue() ? Preferences.INSTANCE.customNotificationScale.getValue().floatValue() : Math.min(UResolution.getWindowWidth() / 1920f, UResolution.getWindowHeight() / 1080f);
        if (scale < 1 && !Preferences.INSTANCE.enableCustomNotificationScale.getValue())
            scale = Math.min(Math.min(1f, UResolution.getWindowWidth() / 1280f), Math.min(1f, UResolution.getWindowHeight() / 800f));
        return (float) (Math.floor(scale / 0.05f) * 0.05f);
    }

    public String getSearchValue() {
        return textInputField.getInput();
    }

    @Override
    public void onScreenClose() {
        if (!screenOpen) return;
        screenOpen = false;
        boolean finished = false;
        try {
            cancelKeyBindRecording();
            if (currentPage != null) currentPage.finishUpAndClose();
            TextInputManager.INSTANCE.stopTextInput();
            finished = true;
        } finally {
            openingPagePending = true;
            lastClosedTime = System.currentTimeMillis();
            isClosed = true;
            consumeEscapeUntilRelease = false;
            shouldDisplayHud = finished && Preferences.INSTANCE.guiOpenAnimation.getValue()
                    && Preferences.INSTANCE.guiClosingAnimation.getValue();
            if (!shouldDisplayHud) animationScaleFactor = transparencyFactor = 0;
            ConfigCore.saveAll();
            super.onScreenClose();
        }
    }

    @Override
    public void removed() {
        try {
            // Sidebar Close and switching to the HUD editor also remove the screen.
            onScreenClose();
        } finally {
            super.removed();
        }
    }

    @EventHandler
    private void onRenderHUD(RenderEvent event) {
        if (!shouldDisplayHud || event.phase == Stage.PRE) return;
        if (Platform.getGuiPlatform().getCurrentScreen() == this) return;

        NanoVGHelper.INSTANCE.setupAndDraw(vg -> draw(vg, null));

        if (transparencyFactor <= 0.01) {
            shouldDisplayHud = false;
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean hasBackgroundBlur() {
        return Preferences.INSTANCE.enableBlur.getValue();
    }

    public boolean isDrawing() {
        return isDrawing;
    }

    public static OneConfigGui create() {
        return INSTANCE == null ? new OneConfigGui() : INSTANCE;
    }

    public static boolean isOpen() {
        return Platform.getGuiPlatform().getCurrentScreen() instanceof OneConfigGui;
    }

    static {
        DUMMY_HANDLER.blockAllInput();
    }
}
