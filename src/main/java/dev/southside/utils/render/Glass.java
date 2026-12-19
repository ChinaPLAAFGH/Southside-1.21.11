package dev.southside.utils.render;

import org.lwjgl.nanovg.NVGColor;
import org.lwjgl.nanovg.NVGPaint;
import org.lwjgl.nanovg.NanoVG;

/**
 * Shared frosted-glass painting used by the HUD, menus and OneConfig widgets.
 *
 * <p>A panel is built from a soft drop shadow, the blurred screen backdrop (when available),
 * a translucent blue/grey tint with a light top sheen and a thin gradient highlight border.
 * Everything is drawn with the caller's current NanoVG transform and global alpha.</p>
 */
public final class Glass {
    public enum Style {
        DARK(
            0x862C4166, 0x99101A2C, 0x732C4166, 0xF20B1220,
            0x73FFFFFF, 0x1FFFFFFF, 0x30FFFFFF,
            0x70101A2C, 0.82F
        ),
        ACCENT(
            0xA63B82F6, 0x992560C7, 0x993B82F6, 0xF21B4A9E,
            0xB3FFFFFF, 0x4DBFDBFE, 0x40FFFFFF,
            0x803B82F6, 0.86F
        ),
        LIGHT(
            0xB8FFFFFF, 0xA6D9E8FA, 0xCCF9FCFF, 0xE6DCE9F9,
            0xCCFFFFFF, 0x40FFFFFF, 0x66FFFFFF,
            0x400E172A, 0.62F
        ),
        SUBTLE(
            0x4DFFFFFF, 0x330B1220, 0x5CFFFFFF, 0x66101A2C,
            0x4DFFFFFF, 0x14FFFFFF, 0x1FFFFFFF,
            0x40000000, 0.55F
        );

        final int tintTop;
        final int tintBottom;
        final int fallbackTop;
        final int fallbackBottom;
        final int borderTop;
        final int borderBottom;
        final int sheen;
        final int shadow;
        final float backdropAlpha;

        Style(int tintTop, int tintBottom, int fallbackTop, int fallbackBottom,
              int borderTop, int borderBottom, int sheen, int shadow, float backdropAlpha) {
            this.tintTop = tintTop;
            this.tintBottom = tintBottom;
            this.fallbackTop = fallbackTop;
            this.fallbackBottom = fallbackBottom;
            this.borderTop = borderTop;
            this.borderBottom = borderBottom;
            this.sheen = sheen;
            this.shadow = shadow;
            this.backdropAlpha = backdropAlpha;
        }
    }

    private Glass() {}

    public static void panel(long vg, float x, float y, float width, float height, float radius) {
        panel(vg, x, y, width, height, radius, Style.DARK, 1.0F, shadowBlur(radius));
    }

    public static void panel(long vg, float x, float y, float width, float height, float radius,
                             Style style, float alpha) {
        panel(vg, x, y, width, height, radius, style, alpha, shadowBlur(radius));
    }

    public static void panel(long vg, float x, float y, float width, float height, float radius,
                             Style style, float alpha, float shadowBlur) {
        panelVarying(vg, x, y, width, height, radius, radius, radius, radius, style, alpha, shadowBlur);
    }

    public static void panelVarying(long vg, float x, float y, float width, float height,
                                    float topLeft, float topRight, float bottomRight, float bottomLeft) {
        panelVarying(vg, x, y, width, height, topLeft, topRight, bottomRight, bottomLeft,
            Style.DARK, 1.0F, shadowBlur(Math.max(topLeft, Math.max(topRight, Math.max(bottomRight, bottomLeft)))));
    }

    public static void panelVarying(long vg, float x, float y, float width, float height,
                                    float topLeft, float topRight, float bottomRight, float bottomLeft,
                                    Style style, float alpha, float shadowBlur) {
        paintPanel(vg, x, y, width, height, topLeft, topRight, bottomRight, bottomLeft,
            style.tintTop, style.tintBottom, style.fallbackTop, style.fallbackBottom,
            style.borderTop, style.borderBottom, style.sheen, style.shadow, style.backdropAlpha,
            alpha, shadowBlur);
    }

    /** Blends two styles, useful for spring/hover transitions without snapping colors. */
    public static void panelTransition(long vg, float x, float y, float width, float height, float radius,
                                       Style from, Style to, float mix, float alpha, float shadowBlur) {
        float t = Math.max(0.0F, Math.min(1.0F, mix));
        paintPanel(vg, x, y, width, height, radius, radius, radius, radius,
            mix(from.tintTop, to.tintTop, t), mix(from.tintBottom, to.tintBottom, t),
            mix(from.fallbackTop, to.fallbackTop, t), mix(from.fallbackBottom, to.fallbackBottom, t),
            mix(from.borderTop, to.borderTop, t), mix(from.borderBottom, to.borderBottom, t),
            mix(from.sheen, to.sheen, t), mix(from.shadow, to.shadow, t),
            from.backdropAlpha + (to.backdropAlpha - from.backdropAlpha) * t,
            alpha, shadowBlur);
    }

    private static void paintPanel(long vg, float x, float y, float width, float height,
                                   float topLeft, float topRight, float bottomRight, float bottomLeft,
                                   int tintTopColor, int tintBottomColor, int fallbackTopColor,
                                   int fallbackBottomColor, int borderTopColor, int borderBottomColor,
                                   int sheenColor, int shadowColor, float backdropAlpha,
                                   float alpha, float shadowBlur) {
        if (width <= 0.0F || height <= 0.0F || alpha <= 0.001F) return;
        if (shadowBlur > 0.0F) {
            float radius = Math.max(topLeft, Math.max(topRight, Math.max(bottomRight, bottomLeft)));
            shadow(vg, x, y, width, height, radius, shadowBlur, withAlpha(shadowColor, alpha));
        }

        int tintTop = withAlpha(tintTopColor, alpha);
        int tintBottom = withAlpha(tintBottomColor, alpha);
        roundedPath(vg, x, y, width, height, topLeft, topRight, bottomRight, bottomLeft);
        boolean blurred = GlassBackdrop.fill(vg, backdropAlpha * alpha);
        if (!blurred) {
            roundedPath(vg, x, y, width, height, topLeft, topRight, bottomRight, bottomLeft);
            fillGradient(vg, x, y, x, y + height,
                withAlpha(fallbackTopColor, alpha), withAlpha(fallbackBottomColor, alpha));
        }

        roundedPath(vg, x, y, width, height, topLeft, topRight, bottomRight, bottomLeft);
        fillGradient(vg, x, y, x, y + height, tintTop, tintBottom);

        float sheenHeight = Math.min(height * 0.58F, 56.0F);
        if (sheenHeight > 1.0F && (sheenColor >>> 24) > 0) {
            roundedPath(vg, x, y, width, height, topLeft, topRight, bottomRight, bottomLeft);
            fillGradient(vg, x, y, x, y + sheenHeight,
                withAlpha(sheenColor, alpha), withAlpha(sheenColor & 0x00FFFFFF, alpha));
        }

        roundedPath(vg, x, y, width, height, topLeft, topRight, bottomRight, bottomLeft);
        strokeGradient(vg, x, y, width, height,
            withAlpha(borderTopColor, alpha), withAlpha(borderBottomColor, alpha), 1.0F);
    }

    /**
     * Blurred, tinted fill without a border or shadow. Used for grouped rows that must
     * tile seamlessly (ArrayList rows, list backgrounds).
     */
    public static void tile(long vg, float x, float y, float width, float height,
                            float topLeft, float topRight, float bottomRight, float bottomLeft,
                            Style style, float alpha) {
        if (width <= 0.0F || height <= 0.0F || alpha <= 0.001F) return;
        roundedPath(vg, x, y, width, height, topLeft, topRight, bottomRight, bottomLeft);
        boolean blurred = GlassBackdrop.fill(vg, style.backdropAlpha * alpha);
        int tint = withAlpha(blurred ? style.tintTop : style.fallbackTop, alpha);
        roundedPath(vg, x, y, width, height, topLeft, topRight, bottomRight, bottomLeft);
        try (NVGColor color = NVGColor.calloc()) {
            setColor(color, tint);
            NanoVG.nvgFillColor(vg, color);
            NanoVG.nvgFill(vg);
        }
    }

    /** Small inline control/track background: tinted glass without a drop shadow. */
    public static void control(long vg, float x, float y, float width, float height, float radius,
                               Style style, float alpha) {
        panel(vg, x, y, width, height, radius, style, alpha, 0.0F);
    }

    public static void shadow(long vg, float x, float y, float width, float height,
                              float radius, float blur, int argb) {
        int alpha = argb >>> 24;
        if (alpha <= 0 || blur <= 0.0F) return;
        try (NVGPaint paint = NVGPaint.calloc();
             NVGColor inner = NVGColor.calloc();
             NVGColor outer = NVGColor.calloc()) {
            setColor(inner, argb);
            setColor(outer, argb & 0x00FFFFFF);
            NanoVG.nvgBoxGradient(vg, x - blur, y - blur, width + blur * 2.0F, height + blur * 2.0F,
                radius + blur, blur, inner, outer, paint);
            NanoVG.nvgBeginPath(vg);
            NanoVG.nvgRoundedRect(vg, x - blur, y - blur, width + blur * 2.0F,
                height + blur * 2.0F, radius + blur);
            NanoVG.nvgRoundedRect(vg, x, y, width, height, radius);
            NanoVG.nvgPathWinding(vg, NanoVG.NVG_HOLE);
            NanoVG.nvgFillPaint(vg, paint);
            NanoVG.nvgFill(vg);
        }
    }

    /** Soft beveled border for accent controls (keeps existing integer color call sites easy). */
    public static void stroke(long vg, float x, float y, float width, float height, float radius,
                              int argb, float widthPx) {
        if (argb >>> 24 == 0 || widthPx <= 0.0F) return;
        roundedPath(vg, x, y, width, height, radius, radius, radius, radius);
        try (NVGColor color = NVGColor.calloc()) {
            setColor(color, argb);
            NanoVG.nvgStrokeWidth(vg, widthPx);
            NanoVG.nvgStrokeColor(vg, color);
            NanoVG.nvgStroke(vg);
        }
    }

    public static int withAlpha(int color, float alpha) {
        float clamped = Math.max(0.0F, Math.min(1.0F, alpha));
        int a = Math.round(((color >>> 24) & 0xFF) * clamped);
        return (color & 0x00FFFFFF) | (a << 24);
    }

    public static int mix(int from, int to, float progress) {
        float t = Math.max(0.0F, Math.min(1.0F, progress));
        int a = Math.round(((from >>> 24) & 0xFF) + (((to >>> 24) & 0xFF) - ((from >>> 24) & 0xFF)) * t);
        int r = Math.round(((from >>> 16) & 0xFF) + (((to >>> 16) & 0xFF) - ((from >>> 16) & 0xFF)) * t);
        int g = Math.round(((from >>> 8) & 0xFF) + (((to >>> 8) & 0xFF) - ((from >>> 8) & 0xFF)) * t);
        int b = Math.round((from & 0xFF) + ((to & 0xFF) - (from & 0xFF)) * t);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private static float shadowBlur(float radius) {
        return Math.max(6.0F, Math.min(24.0F, radius * 0.9F));
    }

    private static void roundedPath(long vg, float x, float y, float width, float height,
                                    float topLeft, float topRight, float bottomRight, float bottomLeft) {
        NanoVG.nvgBeginPath(vg);
        float max = Math.min(width, height) * 0.5F;
        float tl = Math.max(0.0F, Math.min(topLeft, max));
        float tr = Math.max(0.0F, Math.min(topRight, max));
        float br = Math.max(0.0F, Math.min(bottomRight, max));
        float bl = Math.max(0.0F, Math.min(bottomLeft, max));
        if (tl == tr && tr == br && br == bl) {
            NanoVG.nvgRoundedRect(vg, x, y, width, height, tl);
        } else {
            NanoVG.nvgRoundedRectVarying(vg, x, y, width, height, tl, tr, br, bl);
        }
    }

    private static void fillGradient(long vg, float x0, float y0, float x1, float y1,
                                     int from, int to) {
        try (NVGPaint paint = NVGPaint.calloc();
             NVGColor colorFrom = NVGColor.calloc();
             NVGColor colorTo = NVGColor.calloc()) {
            setColor(colorFrom, from);
            setColor(colorTo, to);
            NanoVG.nvgLinearGradient(vg, x0, y0, x1, y1, colorFrom, colorTo, paint);
            NanoVG.nvgFillPaint(vg, paint);
            NanoVG.nvgFill(vg);
        }
    }

    private static void strokeGradient(long vg, float x, float y, float width, float height,
                                       int top, int bottom, float strokeWidth) {
        try (NVGPaint paint = NVGPaint.calloc();
             NVGColor colorTop = NVGColor.calloc();
             NVGColor colorBottom = NVGColor.calloc()) {
            setColor(colorTop, top);
            setColor(colorBottom, bottom);
            NanoVG.nvgLinearGradient(vg, x, y, x, y + height, colorTop, colorBottom, paint);
            NanoVG.nvgStrokeWidth(vg, strokeWidth);
            NanoVG.nvgStrokePaint(vg, paint);
            NanoVG.nvgStroke(vg);
        }
    }

    private static void setColor(NVGColor target, int argb) {
        NanoVG.nvgRGBA((byte) (argb >> 16), (byte) (argb >> 8), (byte) argb, (byte) (argb >>> 24), target);
    }
}
