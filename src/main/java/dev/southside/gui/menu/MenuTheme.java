package dev.southside.gui.menu;

import cc.polyfrost.oneconfig.internal.assets.Colors;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Font;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import cc.polyfrost.oneconfig.utils.color.ColorPalette;
import dev.southside.gui.SouthsideMenuScreen;
import java.util.ArrayList;
import java.util.List;
import java.util.function.LongConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import org.joml.Matrix3x2f;
import org.lwjgl.nanovg.NanoVG;

/** Uses OneConfig's renderer, typefaces and palette. Paints retain their original transform and clip. */
public final class MenuTheme {
    private static final int HOME_LABEL = 0xFF263A4B;
    private static final int HOME_MUTED = 0xFF43596B;
    private static final int HOME_FILL = 0x36F6FAFF;
    private static final int HOME_HIGHLIGHT = 0x8AF6FAFF;
    private static final List<Paint> PAINTS = new ArrayList<>();
    private static ScreenRectangle clip;

    private MenuTheme() {}

    public static void beginPage() {
        PAINTS.clear();
        clip = null;
    }

    public static void setClip(ScreenRectangle rectangle) { clip = rectangle; }

    public static void queue(GuiGraphics context, LongConsumer painter) {
        PAINTS.add(new Paint(new Matrix3x2f(context.pose()), clip, painter));
    }

    public static void flush(GuiGraphics context) {
        if (PAINTS.isEmpty()) return;
        List<Paint> paints = List.copyOf(PAINTS);
        PAINTS.clear();
        NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
            for (Paint paint : paints) {
                NanoVG.nvgSave(vg);
                try {
                    NanoVG.nvgResetTransform(vg);
                    if (paint.clip != null) {
                        NanoVG.nvgScissor(vg, paint.clip.left(), paint.clip.top(),
                                paint.clip.width(), paint.clip.height());
                    }
                    Matrix3x2f m = paint.matrix;
                    NanoVG.nvgTransform(vg, m.m00(), m.m01(), m.m10(), m.m11(), m.m20(), m.m21());
                    paint.painter.accept(vg);
                } finally {
                    NanoVG.nvgRestore(vg);
                }
            }
        });
    }

    public static void title(GuiGraphics context, float x, float y) {
        queue(context, vg -> NanoVGHelper.INSTANCE.drawText(vg, "Southside", x, y, HOME_MUTED, 19, Fonts.SEMIBOLD));
    }

    public static void button(GuiGraphics context, AbstractButton button) {
        button(context, button, button.isHovered());
    }

    public static void button(GuiGraphics context, AbstractButton button, boolean hovered) {
        if (Minecraft.getInstance().screen instanceof SouthsideMenuScreen) {
            homeButton(context, button, hovered);
            return;
        }
        boolean highlighted = button.active && (hovered || button.isFocused());
        int x = button.getX(), y = button.getY(), width = button.getWidth(), height = button.getHeight();
        String label = button.getMessage().getString();
        int fill = highlighted ? ColorPalette.SECONDARY.getHoveredColor() : ColorPalette.SECONDARY.getNormalColor();
        int text = button.active ? Colors.WHITE_90 : Colors.WHITE_50;
        queue(context, vg -> {
            var renderer = NanoVGHelper.INSTANCE;
            renderer.drawRoundedRect(vg, x, y, width, height, fill, 4);
            if (button.isFocused() && button.active) {
                renderer.drawHollowRoundRect(vg, x, y, width, height, Colors.PRIMARY_500, 4, 1);
            }
            float size = 12;
            Font font = font(label);
            NanoVG.nvgIntersectScissor(vg, x + 6, y, width - 12, height);
            String fitted = fit(vg, label, width - 12, size, font);
            if (button instanceof Checkbox checkbox) {
                renderer.drawRoundedRect(vg, x + 10, y + height / 2F - 6, 12, 12,
                        checkbox.selected() ? Colors.PRIMARY_500 : Colors.GRAY_800, 3);
                if (checkbox.selected()) {
                    renderer.drawLine(vg, x + 13, y + height / 2F, x + 16, y + height / 2F + 3, 1.5F, Colors.WHITE);
                    renderer.drawLine(vg, x + 16, y + height / 2F + 3, x + 20, y + height / 2F - 3, 1.5F, Colors.WHITE);
                }
                renderer.drawText(vg, fit(vg, label, width - 42, size, font), x + 32, y + height / 2F, text, size, font);
            } else {
                renderer.drawCenteredText(vg, fitted, x + width / 2F, y + height / 2F, text, size, font);
            }
        });
    }

    private static void homeButton(GuiGraphics context, AbstractButton button, boolean hovered) {
        int x = button.getX(), y = button.getY(), width = button.getWidth(), height = button.getHeight();
        boolean focused = button.active && button.isFocused();
        boolean highlighted = button.active && (hovered || focused);
        int fill = highlighted ? HOME_HIGHLIGHT : HOME_FILL;
        int text = button.active ? HOME_LABEL : HOME_MUTED;
        String label = button.getMessage().getString();
        queue(context, vg -> {
            var renderer = NanoVGHelper.INSTANCE;
            renderer.fillRoundedRect(vg, x, y, width, height, fill, 5);
            if (focused) {
                renderer.fillRoundedRect(vg, x + 5, y + height / 2F - 6, 2, 12, HOME_MUTED, 1);
            }
            Font font = font(label);
            renderer.drawText(vg, fit(vg, label, width - 24, 15, font), x + 12, y + height / 2F, text, 15, font);
        });
    }

    static void secondaryButton(GuiGraphics context, float x, float y, float width, float height,
                                String label, boolean hovered, float fontSize) {
        queue(context, vg -> {
            var renderer = NanoVGHelper.INSTANCE;
            if (hovered) renderer.fillRoundedRect(vg, x, y, width, height, HOME_HIGHLIGHT, height * 0.14F);
            renderer.drawCenteredText(vg, label, x + width / 2F, y + height / 2F,
                    hovered ? HOME_LABEL : HOME_MUTED, fontSize, font(label));
        });
    }

    public static void slider(GuiGraphics context, AbstractSliderButton slider, double value) {        int x = slider.getX(), y = slider.getY(), width = slider.getWidth(), height = slider.getHeight();
        String label = slider.getMessage().getString();
        queue(context, vg -> {
            var renderer = NanoVGHelper.INSTANCE;
            renderer.drawRoundedRect(vg, x, y, width, height, Colors.GRAY_700, 4);
            float trackWidth = width - 8, filled = (float) (trackWidth * value);
            float trackY = y + height - 4;
            renderer.drawRoundedRect(vg, x + 4, trackY, trackWidth, 2, Colors.GRAY_500, 1);
            if (filled > 0) renderer.drawRoundedRect(vg, x + 4, trackY, filled, 2, Colors.PRIMARY_500, 1);
            renderer.drawCircle(vg, x + 4 + filled, trackY + 1, 2.5F, Colors.WHITE_90);
            NanoVG.nvgIntersectScissor(vg, x + 4, y, width - 8, height);
            renderer.drawCenteredText(vg, fit(vg, label, width - 12, 10, font(label)),
                    x + width / 2F, y + (height - 3) / 2F, slider.active ? Colors.WHITE_90 : Colors.WHITE_50, 10, font(label));
        });
    }

    private static Font font(String text) {
        return text.codePoints().anyMatch(c -> c > 255) ? Fonts.WQY : Fonts.REGULAR;
    }

    public static void text(GuiGraphics context, String text, float x, float y, float size, int color) {
        queue(context, vg -> NanoVGHelper.INSTANCE.drawText(vg, text, x, y, color, size, font(text)));
    }

    public static void paragraph(GuiGraphics context, String text, float x, float y, float width) {
        queue(context, vg -> NanoVGHelper.INSTANCE.drawWrappedString(vg, text, x, y, width, Colors.WHITE_80, 13, 1.3F, font(text)));
    }

    public static void arrow(GuiGraphics context, float x, float y, boolean up) {
        queue(context, vg -> {
            float sign = up ? 1 : -1;
            var renderer = NanoVGHelper.INSTANCE;
            renderer.drawRoundedRect(vg, x - 4, y - 5, 20, 18, Colors.GRAY_600, 4);
            renderer.drawLine(vg, x, y + sign * 4, x + 6, y, 1.5F, Colors.WHITE_90);
            renderer.drawLine(vg, x + 6, y, x + 12, y + sign * 4, 1.5F, Colors.WHITE_90);
        });
    }

    public static void row(GuiGraphics context, String title, String detail, int x, int y, int width, int height,
                           boolean selected, boolean hovered) {
        queue(context, vg -> {
            var renderer = NanoVGHelper.INSTANCE;
            renderer.drawRoundedRect(vg, x, y, width, height, selected ? Colors.GRAY_500 : hovered ? Colors.GRAY_700 : Colors.GRAY_800_95, 7);
            if (selected) renderer.drawRoundedRect(vg, x, y + 12, 3, height - 24, Colors.PRIMARY_500, 1.5F);
            NanoVG.nvgIntersectScissor(vg, x + 12, y + 4, width - 24, height - 8);
            renderer.drawText(vg, fit(vg, title, width - 28, 14, font(title)), x + 14,
                    y + (detail.isBlank() ? height / 2F : 18), Colors.WHITE_90, 14, font(title));
            if (!detail.isBlank()) renderer.drawText(vg, fit(vg, detail.replace('\n', ' '), width - 28, 10, font(detail)),
                    x + 14, y + height - 15, Colors.WHITE_60, 10, font(detail));
        });
    }

    public static void scrollbar(GuiGraphics context, float x, float y, float height, float contentHeight, float offset) {
        queue(context, vg -> {
            float thumb = Math.max(22, height * height / contentHeight);
            float position = (height - thumb) * offset / Math.max(1, contentHeight - height);
            NanoVGHelper.INSTANCE.drawRoundedRect(vg, x, y + position, 3, thumb, Colors.GRAY_400_80, 1.5F);
        });
    }

    private static String fit(long vg, String text, float width, float size, Font font) {
        var renderer = NanoVGHelper.INSTANCE;
        if (renderer.getTextWidth(vg, text, size, font) <= width) return text;
        int end = text.length();
        while (end > 0) {
            end = text.offsetByCodePoints(end, -1);
            String shortened = text.substring(0, end) + "…";
            if (renderer.getTextWidth(vg, shortened, size, font) <= width) return shortened;
        }
        return "";
    }

    private record Paint(Matrix3x2f matrix, ScreenRectangle clip, LongConsumer painter) {}
}
