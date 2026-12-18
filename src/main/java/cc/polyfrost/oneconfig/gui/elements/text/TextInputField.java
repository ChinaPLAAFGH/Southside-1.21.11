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

package cc.polyfrost.oneconfig.gui.elements.text;

import cc.polyfrost.oneconfig.events.EventManager;
import cc.polyfrost.oneconfig.gui.OneConfigGui;
import dev.southside.input.TextInputManager;
import dev.southside.input.TextInputTarget;
import cc.polyfrost.oneconfig.events.event.RenderEvent;
import dev.southside.event.Stage;
import cc.polyfrost.oneconfig.gui.elements.BasicElement;
import cc.polyfrost.oneconfig.internal.assets.Colors;
import dev.southside.orbit.EventHandler;
import cc.polyfrost.oneconfig.libs.universal.UKeyboard;
import cc.polyfrost.oneconfig.platform.Platform;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.asset.SVG;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import cc.polyfrost.oneconfig.renderer.scissor.Scissor;
import cc.polyfrost.oneconfig.renderer.scissor.ScissorHelper;
import cc.polyfrost.oneconfig.utils.InputHandler;
import cc.polyfrost.oneconfig.utils.MathUtils;
import cc.polyfrost.oneconfig.utils.TextUtils;
import org.lwjgl.glfw.GLFW;
import java.util.ArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

public class TextInputField extends BasicElement implements TextInputTarget {

    protected final String defaultText;
    protected final boolean multiLine;
    private float radius;
    private float boarderThickness = 1f;
    private float textSize = 12f;
    protected String input, selectedText;
    protected boolean password;
    protected int caretPos;
    protected float x, y;
    protected float start, end;
    protected int startLine, endLine;
    protected long vg;
    protected int prevCaret = 0;
    protected boolean isDoubleClick = false;
    protected boolean onlyNums = false;
    protected boolean errored = false;
    protected boolean centered = false;
    protected SVG icon;
    protected ArrayList<String> wrappedText = null;
    private long clickTimeD1;
    private boolean pendingDoubleClick;
    private InputHandler inputHandler;
    private static final long DOUBLE_CLICK_INTERVAL_MILLIS = 300L;
    private int lines = 1;
    private static boolean anyCheckInit = false;
    private static boolean isAnySelected = false;

    public TextInputField(int width, int height, String defaultText, boolean multiLine, boolean password, SVG icon, float radius) {
        super(width, height, false);
        if (!anyCheckInit) {
            anyCheckInit = true;
            EventManager.INSTANCE.register(new TextInputSelectionChecker());
        }
        this.multiLine = multiLine;
        this.defaultText = defaultText;
        this.password = password;
        this.input = "";
        this.icon = icon;
        this.radius = radius;
    }

    public TextInputField(int width, int height, String defaultText, boolean multiLine, boolean password, SVG icon) {
        this(width, height, defaultText, multiLine, password, null, 12);
    }

    public TextInputField(int width, int height, String defaultText, boolean multiLine, boolean password) {
        this(width, height, defaultText, multiLine, password, null, 12);
    }

    public TextInputField(int width, int height, boolean centered, String defaultText) {
        this(width, height, defaultText, false, false, null, 12);
        this.centered = centered;
    }

    public TextInputField(int width, int height, boolean centered, float radius) {
        this(width, height, "", false, false, null, radius);
        setCentered(centered);
    }


    public static boolean isAllowedCharacter(int character) {
        return character != 167 && character >= ' ' && character != 127;
    }

    public void onlyAcceptNumbers(boolean state) {
        onlyNums = state;
    }

    public String getInput() {
        return input;
    }

    public void setInput(String input) {
        this.input = input;
    }

    public boolean getPassword() {
        return password;
    }

    public void setPassword(boolean password) {
        this.password = password;
    }

    public void setCentered(boolean centered) {
        this.centered = centered;
    }

    public boolean isErrored() {
        return errored;
    }

    public void setErrored(boolean errored) {
        this.errored = errored;
    }

    @Override
    public void draw(long vg, float x, float y, InputHandler inputHandler) {
        ScissorHelper scissorHelper = ScissorHelper.INSTANCE;
        NanoVGHelper nanoVGHelper = NanoVGHelper.INSTANCE;

        this.x = x;
        this.y = y;
        this.vg = vg;
        try {
            this.inputHandler = inputHandler;
            nanoVGHelper.drawRoundedRect(vg, x + boarderThickness, y + boarderThickness, width - boarderThickness * 2, height - boarderThickness * 2, Colors.GRAY_850, radius);
            int colorOutline = errored ? Colors.ERROR_700 : Colors.GRAY_700;
            if (!toggled)
                nanoVGHelper.drawHollowRoundRect(vg, x, y, width - 0.5f, height - 0.5f, colorOutline, radius, boarderThickness);
            else {
                nanoVGHelper.drawHollowRoundRect(vg, x, y, width - 0.5f, height - 0.5f, errored ? Colors.ERROR_600 : Colors.PRIMARY_600, radius, boarderThickness);
            }
            Scissor scissor = scissorHelper.scissor(vg, x, y, width, height);
            super.update(x, y, inputHandler);
            if (Platform.getMousePlatform().isButtonDown(0) && !hovered) {
                onClose();
                toggled = false;
            }

            int color = toggled ? Colors.WHITE : Colors.WHITE_60;
            if (!toggled) caretPos = input.length();
            if (caretPos > input.length()) caretPos = input.length();
            if (prevCaret > input.length()) prevCaret = input.length();
            if (caretPos < 0) caretPos = 0;
            if (prevCaret < 0) prevCaret = 0;
            if (icon != null) {
                nanoVGHelper.drawSvg(vg, icon, x + 10, y + height / 2f - 10f, 20, 20, color);
                x += 18 + 18;
                this.x = x;
            }
            float width;
            StringBuilder s = new StringBuilder();
            if (multiLine) {
                wrappedText = TextUtils.wrapText(vg, input, this.width - 24, textSize, Fonts.REGULAR);
                lines = wrappedText.size();
                if (!toggled) caretPos = wrappedText.get(wrappedText.size() - 1).length();
                int caretLine = (int) MathUtils.clamp(getCaretLine(caretPos), 0, wrappedText.size() - 1);
                width = nanoVGHelper.getTextWidth(vg, wrappedText.get(caretLine).substring(0, getLineCaret(caretPos)), textSize, Fonts.REGULAR);
            } else if (!password) {
                width = nanoVGHelper.getTextWidth(vg, input.substring(0, caretPos), textSize, Fonts.REGULAR);
            } else {
                for (int i = 0; i < input.length(); i++) {
                    s.append("*");
                }
                width = nanoVGHelper.getTextWidth(vg, s.substring(0, caretPos), textSize, Fonts.REGULAR);
            }
            float halfTextWidth = this.getTextWidth(vg, input) / 2f;
            if (start != 0f && end != 0f && toggled) {
                if (!multiLine) {
                    nanoVGHelper.drawRect(vg, start, y + height / 2f - 10, end, 20, Colors.GRAY_300);
                } else if (startLine == endLine) {
                    nanoVGHelper.drawRect(vg, start, y + 10 + 24 * startLine, end, 20, Colors.GRAY_300);
                } else {
                    nanoVGHelper.drawRect(vg, start, y + 10 + 24 * startLine, this.width - 24, 20, Colors.GRAY_300);
                    for (int i = startLine + 1; i < endLine; i++) {
                        nanoVGHelper.drawRect(vg, x + 12, y + 10 + 24 * i, this.width - 24, 20, Colors.GRAY_300);
                    }
                    nanoVGHelper.drawRect(vg, x + 12, y + 10 + 24 * endLine, end, 20, Colors.GRAY_300);
                }
            }
            if (hovered) {
                if (Platform.getMousePlatform().isButtonDown(0) && !isDoubleClick) {
                    if (multiLine) {
                        int caretLine = Math.max(0, Math.min(wrappedText.size() - 1, (int) Math.floor((inputHandler.mouseY() - y - 10) / 24f)));
                        caretPos = calculatePos(inputHandler.mouseX(), wrappedText.get(caretLine));
                        for (int i = 0; i < caretLine; i++) caretPos += wrappedText.get(i).length();
                    } else caretPos = calculatePos(inputHandler.mouseX(), input);
                    if (caretPos > prevCaret) {
                        if (!centered) start = x + 12 + this.getTextWidth(vg, input.substring(0, prevCaret));
                        else
                            start = x + this.width / 2f - halfTextWidth + this.getTextWidth(vg, input.substring(0, prevCaret));
                        end = this.getTextWidth(vg, input.substring(prevCaret, caretPos));
                        selectedText = input.substring(prevCaret, caretPos);
                    } else {
                        if (!centered) start = x + 12 + this.getTextWidth(vg, input.substring(0, prevCaret));
                        else
                            start = x + this.width / 2f - halfTextWidth + this.getTextWidth(vg, input.substring(0, prevCaret));
                        end = -this.getTextWidth(vg, input.substring(caretPos, prevCaret));
                        selectedText = input.substring(caretPos, prevCaret);
                    }
                }
            }

            float globalAlpha = nanoVGHelper.getGlobalAlpha();
            if (toggled && !disabled && Minecraft.getInstance().screen instanceof OneConfigGui) {
                float caretX = centered && !multiLine
                        ? x + this.width / 2f - halfTextWidth + width : x + width + 12;
                float caretY = multiLine ? y + 20 + getCaretLine(caretPos) * 24 : y + height / 2f;
                TextInputManager.INSTANCE.setNanoVgArea(this, vg, caretX, caretY - 10,
                        caretX + 1, caretY + 10, password);
            } else {
                TextInputManager.INSTANCE.stopTextInput(this);
            }
            if (disabled) nanoVGHelper.setAlpha(vg, 0.5f);
            if (toggled) {
                if (multiLine) {
                    float lineY = y + 20 + getCaretLine(caretPos) * 24;
                    nanoVGHelper.drawLine(vg, x + width + 12, lineY - 10, x + width + 12, lineY + 10, 1, Colors.WHITE);
                } else if (!centered) {
                    nanoVGHelper.drawLine(vg, x + width + 12, y + height / 2f - 10, x + width + 12, y + height / 2f + 10, 1, Colors.WHITE);
                } else {
                    nanoVGHelper.drawLine(vg, x + this.width / 2f - halfTextWidth + width, y + height / 2f - 10, x + this.width / 2f - halfTextWidth + width, y + height / 2f + 10, 1, Colors.WHITE);
                }
            }


            if (input.equals("")) {
                if (multiLine) {
                    nanoVGHelper.drawText(vg, defaultText, x + 12, y + 16, color, textSize, Fonts.REGULAR);
                } else if (!centered) {
                    nanoVGHelper.drawText(vg, defaultText, x + 12, y + height / 2f, color, textSize, Fonts.REGULAR);
                } else {
                    nanoVGHelper.drawText(vg, defaultText, x + this.width / 2f - halfTextWidth, y + height / 2f, color, textSize, Fonts.REGULAR);
                }
            }

            if (!password) {
                if (multiLine) {
                    float textY = y + 20;
                    for (String line : wrappedText) {
                        nanoVGHelper.drawText(vg, line, x + 12, textY, color, textSize, Fonts.REGULAR);
                        textY += 24;
                    }
                } else if (!centered) {
                    nanoVGHelper.drawText(vg, input, x + 12, y + height / 2f, color, textSize, Fonts.REGULAR);
                } else {
                    nanoVGHelper.drawText(vg, input, x + this.width / 2f - halfTextWidth, y + height / 2f, color, textSize, Fonts.REGULAR);
                }
            } else {
                nanoVGHelper.drawText(vg, s.toString(), x + 12, y + height / 2f, color, textSize, Fonts.REGULAR);
            }
            nanoVGHelper.setAlpha(vg, globalAlpha);
            scissorHelper.resetScissor(vg, scissor);
        } catch (Exception e) {
            e.printStackTrace();
        }
        if (toggled) {
            isAnySelected = true;
        }
    }

    public void charTyped(int character) {
        if (UKeyboard.isCtrlKeyDown() && !TextInputManager.INSTANCE.isCommittingText()
                || !Character.isValidCodePoint(character)) return;
        commitText(Character.toString(character));
    }

    @Override
    public void commitText(String text) {
        if (!toggled || disabled) return;
        StringBuilder accepted = new StringBuilder();
        text.codePoints().filter(codePoint -> isAllowedCharacter(codePoint) && Character.isDefined(codePoint)
                && (!onlyNums || Character.isDigit(codePoint) || codePoint == '.'))
                .forEach(accepted::appendCodePoint);
        if (accepted.isEmpty()) return;
        int from = Math.max(0, Math.min(input.length(), caretPos));
        int to = from;
        if (selectedText != null) {
            from = Math.min(input.length(), Math.max(0, Math.min(caretPos, prevCaret)));
            to = Math.max(from, Math.min(input.length(), Math.max(caretPos, prevCaret)));
        }
        input = input.substring(0, from) + accepted + input.substring(to);
        caretPos = from + accepted.length();
        prevCaret = caretPos;
        selectedText = null;
        start = end = 0f;
    }

    @Override
    public void releaseTextInputFocus() {
        toggled = false;
        selectedText = null;
        start = end = 0f;
    }

    public void keyPressed(int key) {
        if (key == GLFW.GLFW_KEY_KP_ENTER) key = GLFW.GLFW_KEY_ENTER;
        try {
            if (toggled) {
                if (cc.polyfrost.oneconfig.libs.universal.UKeyboard.isCopy(key)) {
                    if (selectedText != null && start != 0f && end != 0f) {
                        Minecraft.getInstance().keyboardHandler.setClipboard(selectedText);
                    }
                    return;
                }
                if (cc.polyfrost.oneconfig.libs.universal.UKeyboard.isPaste(key)) {
                    try {
                        String clip = Minecraft.getInstance().keyboardHandler.getClipboard();
                        commitText(clip);
                        return;
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                }
                if (key == GLFW.GLFW_KEY_DELETE) {
                    input = "";
                }


                if (UKeyboard.isCtrlKeyDown()) {
                    if (key == GLFW.GLFW_KEY_BACKSPACE && !UKeyboard.isKeyComboCtrlX(key)) {
                        try {
                            input = input.substring(0, input.lastIndexOf(" "));
                            caretPos = input.length();
                        } catch (Exception e) {
                            input = "";
                            caretPos = 0;
                        }
                        return;
                    }
                    if (cc.polyfrost.oneconfig.libs.universal.UKeyboard.isSelectAll(key)) {
                        prevCaret = 0;
                        caretPos = input.length();
                        start = !centered ? x + 12 : x + this.width / 2f - this.getTextWidth(vg, input) / 2f;
                        selectedText = input;
                        if (!multiLine) end = this.getTextWidth(vg, input);
                        if (multiLine) {
                            end = this.getTextWidth(vg, wrappedText.get(wrappedText.size() - 1));
                            startLine = 0;
                            endLine = wrappedText.size() - 1;
                        }
                        return;
                    }
                    if (cc.polyfrost.oneconfig.libs.universal.UKeyboard.isCut(key)) {
                        if (selectedText != null && start != 0f && end != 0f) {
                            Minecraft.getInstance().keyboardHandler.setClipboard(selectedText);
                            key = GLFW.GLFW_KEY_BACKSPACE;
                        } else return;
                    }
                    if (key == GLFW.GLFW_KEY_LEFT) {
                        caretPos = input.substring(0, caretPos).lastIndexOf(' ') + 1;
                    }
                    if (key == GLFW.GLFW_KEY_RIGHT) {
                        caretPos = input.indexOf(' ', caretPos);
                        if (caretPos == -1) caretPos = input.length();
                    }

                }
                if (key == GLFW.GLFW_KEY_BACKSPACE) {
                    if (input.length() > 0) {
                        if (start != 0f && end != 0f) {
                            start = 0f;
                            end = 0f;
                            if (caretPos > prevCaret) {
                                input = input.substring(0, prevCaret) + input.substring(caretPos);
                                caretPos = prevCaret;
                            }
                            if (caretPos < prevCaret) {
                                input = input.substring(0, caretPos) + input.substring(prevCaret);
                            }
                            prevCaret = caretPos;
                            selectedText = null;
                            return;
                        }
                        if (caretPos > 0) {
                            int previous = input.offsetByCodePoints(caretPos, -1);
                            input = input.substring(0, previous) + input.substring(caretPos);
                            caretPos = previous;
                        }
                        prevCaret = caretPos;
                        selectedText = null;
                    }
                    return;
                }
                if (key == GLFW.GLFW_KEY_TAB) {
                    if (onlyNums) return;
                    input += "    ";
                    caretPos += 4;
                    return;
                }

                if (key == GLFW.GLFW_KEY_RIGHT) {
                    if (caretPos < input.length()) caretPos = input.offsetByCodePoints(caretPos, 1);
                    selectedText = null;
                    prevCaret = caretPos;
                    if (start != 0f && end != 0f) {
                        start = 0f;
                        end = 0f;
                    }
                    return;
                }
                if (key == GLFW.GLFW_KEY_LEFT) {
                    if (caretPos > 0) caretPos = input.offsetByCodePoints(caretPos, -1);
                    selectedText = null;
                    prevCaret = caretPos;
                    if (start != 0f && end != 0f) {
                        start = 0f;
                        end = 0f;
                    }
                    return;
                }
                if (key == GLFW.GLFW_KEY_UP || key == GLFW.GLFW_KEY_PAGE_UP) {
                    caretPos = 0;
                    if (start != 0f && end != 0f) {
                        start = 0f;
                        end = 0f;
                    }
                    return;
                }
                if (key == GLFW.GLFW_KEY_DOWN || key == GLFW.GLFW_KEY_PAGE_DOWN) {
                    caretPos = input.length();
                    if (start != 0f && end != 0f) {
                        start = 0f;
                        end = 0f;
                    }
                    return;
                }


                if (key == GLFW.GLFW_KEY_ENTER) {
                    onClose();
                    toggled = false;
                    if (start != 0f && end != 0f) {
                        start = 0f;
                        end = 0f;
                    }
                }
                if (key == GLFW.GLFW_KEY_END) {
                    onClose();
                    toggled = false;
                }


            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    @Override
    public void onClick() {
        toggled = true;
    }

    public void onClick(int button) {
        if (hovered && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            if (multiLine) {
                int caretLine = Math.max(0, Math.min(wrappedText.size() - 1,
                        (int) Math.floor((inputHandler.mouseY() - y - 10) / 24f)));
                caretPos = calculatePos(inputHandler.mouseX(), wrappedText.get(caretLine));
            } else {
                prevCaret = calculatePos(inputHandler.mouseX(), input);
            }
            long clickTime = System.currentTimeMillis();
            if (clickTime - clickTimeD1 < DOUBLE_CLICK_INTERVAL_MILLIS) {
                onDoubleClick(inputHandler);
                isDoubleClick = true;
                pendingDoubleClick = false;
            } else {
                pendingDoubleClick = true;
            }
            clickTimeD1 = clickTime;
        }
    }

    public void onMouseReleased(int button) {
        if (hovered && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            if (pendingDoubleClick && !isDoubleClick) {
                start = 0f;
                end = 0f;
                prevCaret = caretPos;
            }
            isDoubleClick = false;
            pendingDoubleClick = false;
        }
    }

    private void onDoubleClick(InputHandler inputHandler) {
        prevCaret = input.substring(0, caretPos).lastIndexOf(' ') + 1;
        caretPos = input.indexOf(' ', caretPos);
        if (caretPos == -1) caretPos = input.length();
        selectedText = input.substring(prevCaret, caretPos);
        if (multiLine) {
            int caretLine = Math.max(0, Math.min(wrappedText.size() - 1, (int) Math.floor((inputHandler.mouseY() - y - 10) / 24f)));
            startLine = caretLine;
            endLine = caretLine;
            start = x + 12 + this.getTextWidth(vg, wrappedText.get(caretLine).substring(0, getLineCaret(prevCaret)));
            end = this.getTextWidth(vg, wrappedText.get(caretLine).substring(getLineCaret(prevCaret), getLineCaret(caretPos)));
        } else {
            start = x + 12 + this.getTextWidth(vg, input.substring(0, prevCaret));
            end = this.getTextWidth(vg, input.substring(prevCaret, caretPos));
        }
    }

    private int calculatePos(float pos, String string) {
        if (centered) pos -= 12;
        String s1 = "";
        int i;
        for (char c : string.toCharArray()) {
            if (pos - x - 12 < 0) {
                return 0;
            }
            if (pos - x - 12 > this.getTextWidth(vg, string)) {
                return string.length();
            }
            s1 += c;
            i = (int) this.getTextWidth(vg, s1);
            if (i >= pos - x - 16) {
                return s1.length();
            }
        }
        return 0;
    }

    public void onClose() {
        TextInputManager.INSTANCE.stopTextInput(this);
    }

    public boolean onEscape() {
        if (!toggled) return false;
        releaseTextInputFocus();
        onClose();
        return true;
    }

    private float getTextWidth(long vg, String s) {
        if (password) {
            StringBuilder s1 = new StringBuilder();
            while (s1.length() < s.length()) {
                s1.append('*');
            }
            s = s1.toString();
        }
        return NanoVGHelper.INSTANCE.getTextWidth(vg, s, textSize, Fonts.REGULAR);
    }

    private int getCaretLine(int caret) {
        int pos = 0;
        for (int i = 0; i < wrappedText.size(); i++) {
            pos += wrappedText.get(i).length();
            if (pos < caret - 1) continue;
            return i;
        }
        return 0;
    }

    private float getCaretX(int caret) {
        int pos = 0;
        NanoVGHelper nanoVGHelper = NanoVGHelper.INSTANCE;
        for (String text : wrappedText) {
            float length = nanoVGHelper.getTextWidth(vg, text, textSize, Fonts.REGULAR);
            if (pos + length < caret) {
                pos += length;
                continue;
            }
            return nanoVGHelper.getTextWidth(vg, text.substring(0, caret - pos), textSize, Fonts.REGULAR);
        }
        return 0;
    }

    private int getLineCaret(int caret) {
        int pos = 0;
        for (String text : wrappedText) {
            int length = text.length();
            if (pos + length < caret - 1) {
                pos += length;
                continue;
            }
            return caret - pos;
        }
        return 0;
    }

    public int getLines() {
        return lines;
    }

    public void setBoarderThickness(float thickness) {
        this.boarderThickness = thickness;
    }

    public void setFontSize(float textSize) {
        this.textSize = textSize;
    }

    public static boolean isAnySelected() {
        return isAnySelected;
    }

    private static class TextInputSelectionChecker {
        @EventHandler
        private void onRender(RenderEvent event) {
            if (event.phase == Stage.PRE) {
                isAnySelected = false;
            }
        }
    }
}
