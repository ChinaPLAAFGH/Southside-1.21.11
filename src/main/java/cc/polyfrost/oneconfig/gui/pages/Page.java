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

package cc.polyfrost.oneconfig.gui.pages;

import dev.southside.utils.render.Glass;
import cc.polyfrost.oneconfig.gui.OneConfigGui;
import cc.polyfrost.oneconfig.gui.animations.Animation;
import cc.polyfrost.oneconfig.gui.animations.ColorAnimation;
import cc.polyfrost.oneconfig.gui.animations.EaseOutQuad;
import cc.polyfrost.oneconfig.internal.assets.Colors;
import cc.polyfrost.oneconfig.platform.Platform;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.scissor.Scissor;
import cc.polyfrost.oneconfig.renderer.scissor.ScissorHelper;
import cc.polyfrost.oneconfig.utils.InputHandler;
import cc.polyfrost.oneconfig.utils.color.ColorPalette;

import java.util.ArrayList;
import java.util.Objects;

/**
 * A page is a 1056x728 rectangle of the GUI. It is the main content of the gui, and can be switched back and forwards easily. All the content of OneConfig is in a page.
 */
public abstract class Page {
    protected final String title;
    protected Animation scrollAnimation;
    private final ColorAnimation colorAnimation = new ColorAnimation(new ColorPalette(Colors.TRANSPARENT, Colors.GRAY_400_60, Colors.GRAY_400_60), 200);
    protected float scrollTarget;
    private long scrollTime;
    private boolean mouseWasDown, dragging;
    private float yStart, dragStartScroll, dragScrollScale;
    protected float scroll;
    public final ArrayList<Page> parents = new ArrayList<>();
    private String previousSearch = "";

    public Page(String title) {
        this.title = title;
    }

    public abstract void draw(long vg, int x, int y, InputHandler inputHandler);

    /**
     * Use this method to draw elements that are static on the page (ignore the scrolling).
     *
     * @return the total height of the elements, so they are excluded from the scissor rectangle.
     */
    public int drawStatic(long vg, int x, int y, InputHandler inputHandler) {
        return 0;
    }

    public void finishUpAndClose() {
        scroll = 0;
        scrollTarget = 0;
        scrollTime = 0;
        scrollAnimation = null;
        dragging = false;
        mouseWasDown = false;
    }

    public void scrollWithDraw(long vg, int x, int y, InputHandler inputHandler) {
        scrollWithDraw(vg, x, y, 1056, 728, inputHandler);
    }

    /** Reuse page scrolling for a smaller viewport, including scrollbar dragging. */
    public void scrollWithDraw(long vg, int x, int y, int width, int height, InputHandler inputHandler) {
        ScissorHelper scissorHelper = ScissorHelper.INSTANCE;
        int maxScroll = getMaxScrollHeight();
        int scissorOffset = Math.max(0, Math.min(height - 1, drawStatic(vg, x, y, inputHandler)));
        if (OneConfigGui.INSTANCE != null) {
            if (!Objects.equals(previousSearch, OneConfigGui.INSTANCE.getSearchValue())) {
                previousSearch = OneConfigGui.INSTANCE.getSearchValue();
                finishUpAndClose();
            }
        }
        scroll = scrollAnimation == null ? scrollTarget : scrollAnimation.get();
        float limit = Math.max(0, maxScroll - height);
        float viewportHeight = height - scissorOffset;
        scrollTarget = Math.max(-limit, Math.min(0, scrollTarget));
        scroll = Math.max(-limit, Math.min(0, scroll));
        float scrollBarLength = Math.min(viewportHeight, Math.max(24f,
                viewportHeight * viewportHeight / Math.max(viewportHeight, maxScroll - scissorOffset)));
        float travel = viewportHeight - scrollBarLength;
        float scrollBarY = y + scissorOffset + (limit == 0 ? 0 : -scroll / limit * travel);
        boolean inside = inputHandler.isAreaHovered(x, y + scissorOffset, width, viewportHeight);
        boolean scrollHover = limit > 0 && inputHandler.isAreaHovered(
                x + width - 14, scrollBarY, 12, scrollBarLength);
        boolean mouseDown = Platform.getMousePlatform().isButtonDown(0);
        boolean wasDragging = dragging;
        if (!mouseDown || limit == 0) dragging = false;
        if (scrollHover && mouseDown && !mouseWasDown) {
            yStart = inputHandler.mouseY();
            dragStartScroll = scroll;
            dragScrollScale = travel > 0 ? limit / travel : 0;
            dragging = true;
        }
        mouseWasDown = mouseDown;
        float dWheel = limit > 0 ? (float) inputHandler.getDWheel() : 0;
        if (dragging) {
            float scale = travel > 0 ? limit / travel : 0;
            if (scale != dragScrollScale) {
                yStart = inputHandler.mouseY();
                dragStartScroll = scroll;
                dragScrollScale = scale;
            }
            scrollTarget = Math.max(-limit, Math.min(0,
                    dragStartScroll - (inputHandler.mouseY() - yStart) * dragScrollScale));
            scroll = scrollTarget;
            scrollAnimation = null;
            scrollTime = System.currentTimeMillis();
        } else if (limit > 0 && inside) {
            if (dWheel != 0) {
                scrollTarget = Math.max(-limit, Math.min(0, scrollTarget + dWheel));
                scrollAnimation = new EaseOutQuad(150, scroll, scrollTarget, false);
                scrollTime = System.currentTimeMillis();
            }
        }
        if (scrollAnimation != null && scrollAnimation.isFinished()) scrollAnimation = null;
        Scissor scissor = scissorHelper.scissor(vg, x, y + scissorOffset, width, viewportHeight);
        // Clip input as well as drawing; a scrollbar release must not select a row.
        Scissor inputScissor = !inside || dragging || wasDragging
                ? inputHandler.blockAllInput()
                : inputHandler.blockInputArea(x + width - 14, y, limit > 0 ? 14 : 0, height);
        try {
            draw(vg, x, (int) (y + scroll), inputHandler);
        } finally {
            inputHandler.stopBlock(inputScissor);
            scissorHelper.resetScissor(vg, scissor);
        }
        // Let nested pages consume the wheel first, then discard unused input for this frame.
        if (limit == 0) inputHandler.getDWheel();
        if (limit > 0) {
            scrollBarY = y + scissorOffset - scroll / limit * travel;
            boolean scrollTimePeriod = System.currentTimeMillis() - scrollTime < 1000;
            Glass.control(vg, x + width - 8, scrollBarY, 4, scrollBarLength, 4.0F,
                    (scrollHover || dragging || scrollTimePeriod) ? Glass.Style.LIGHT : Glass.Style.SUBTLE, 1.0F);
        }
    }

    public String getTitle() {
        return title;
    }

    public void onCharTyped(int codePoint) {
    }

    public void onKeyPressed(int keyCode) {
    }

    /** Return true only when Escape dismissed an active page control. */
    public boolean onEscape() {
        return false;
    }

    public void onMouseClicked(double mouseX, double mouseY, int button) {
    }

    public void onMouseReleased(double mouseX, double mouseY, int button) {
    }

    /**
     * Overwrite this method and make it return true if you want this to always be the base in breadcrumbs
     */
    public boolean isBase() {
        return false;
    }

    /**
     * Use this method to set the maximum scroll height of the page.
     */
    public int getMaxScrollHeight() {
        return 728;
    }
}
