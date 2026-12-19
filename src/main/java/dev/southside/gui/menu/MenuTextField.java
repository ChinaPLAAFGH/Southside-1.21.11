package dev.southside.gui.menu;

import cc.polyfrost.oneconfig.internal.assets.Colors;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import dev.southside.input.TextInputManager;
import dev.southside.input.TextInputTarget;
import dev.southside.utils.render.Glass;
import dev.southside.mixin.accessors.TextFieldWidgetAccessor;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.util.Util;
import org.lwjgl.nanovg.NanoVG;

/** Text and caret use the same NanoVG advances for painting, selection and mouse input. */
final class MenuTextField {
    private float[] advances = {0};
    private String measuredText;
    private float offset;

    void draw(GuiGraphics context, EditBox field) {
        MenuTheme.queue(context, vg -> {
            var renderer = NanoVGHelper.INSTANCE;
            String text = field.getValue();
            if (!text.equals(measuredText)) {
                measuredText = text;
                advances = new float[text.length() + 1];
                for (int end = 0; end < text.length();) {
                    int next = text.offsetByCodePoints(end, 1);
                    float advance = renderer.getTextWidth(vg, text.substring(0, next), 13, Fonts.WQY);
                    for (int i = end + 1; i <= next; i++) advances[i] = advance;
                    end = next;
                }
            }
            int cursor = Math.min(field.getCursorPosition(), text.length());
            int selected = Math.min(((TextFieldWidgetAccessor) field).selectionEnd(), text.length());
            float innerWidth = field.getWidth() - 20;
            if (advances[cursor] - offset > innerWidth) offset = advances[cursor] - innerWidth;
            if (advances[cursor] < offset) offset = advances[cursor];
            offset = Math.max(0, Math.min(offset, Math.max(0, advances[text.length()] - innerWidth)));
            float x = field.getX(), y = field.getY(), height = field.getHeight();
            Glass.control(vg, x, y, field.getWidth(), height, 8.0F,
                    field.isFocused() ? Glass.Style.DARK : Glass.Style.SUBTLE, 1.0F);
            if (field.isFocused()) Glass.stroke(vg, x, y, field.getWidth(), height, 8.0F, Colors.PRIMARY_500, 1.0F);
            NanoVG.nvgIntersectScissor(vg, x + 8, y + 2, field.getWidth() - 16, height - 4);
            float start = x + 10 - offset;
            if (field.isFocused() && cursor != selected) {
                renderer.drawRect(vg, start + Math.min(advances[cursor], advances[selected]), y + 7,
                        Math.abs(advances[cursor] - advances[selected]), height - 14, Colors.PRIMARY_600);
            }
            renderer.drawText(vg, text, start, y + height / 2, Colors.WHITE_90, 13, Fonts.WQY);
            if (field.isFocused() && ((TextFieldWidgetAccessor) field).editable()) {
                float caret = start + advances[cursor];
                if (Util.getMillis() / 500 % 2 == 0) renderer.drawRect(vg, caret, y + 8, 1, height - 16, Colors.WHITE);
                TextInputManager.INSTANCE.setGuiArea((TextInputTarget) field, context, caret, y + 6, caret + 1, y + height - 6);
            }
        });
    }

    void click(EditBox field, double mouseX, boolean selecting) {
        double x = mouseX - field.getX() - 10 + offset;
        int cursor = 0;
        String text = field.getValue();
        while (cursor < text.length()) {
            int next = text.offsetByCodePoints(cursor, 1);
            if (next >= advances.length || x < (advances[cursor] + advances[next]) * 0.5) break;
            cursor = next;
        }
        field.moveCursorTo(cursor, selecting || cc.polyfrost.oneconfig.libs.universal.UKeyboard.isShiftKeyDown());
    }
}
