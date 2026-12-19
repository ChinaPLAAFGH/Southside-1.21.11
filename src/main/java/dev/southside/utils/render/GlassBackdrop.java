package dev.southside.utils.render;

import com.mojang.blaze3d.opengl.GlStateManager;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import net.minecraft.client.Minecraft;
import org.lwjgl.nanovg.NVGPaint;
import org.lwjgl.nanovg.NanoVG;
import org.lwjgl.nanovg.NanoVGGL3;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL13C;
import org.lwjgl.opengl.GL30C;

/**
 * Builds a small frosted copy of the current screen and exposes it to NanoVG as an image.
 *
 * <p>Four linear-filtered half-resolution blits approximate a 16x16 box blur. That is
 * enough for frosted glass, costs almost nothing and avoids relying on custom shaders
 * whose fixed-function plumbing can conflict with the 1.21.11 render pipeline.</p>
 */
public final class GlassBackdrop {
    private static final int LEVELS = 4;
    // NVG_IMAGE_FLIPY is not exposed by LWJGL's NanoVGGL3 constants.
    private static final int NVG_IMAGE_FLIPY = 1 << 3;
    private static final TextureTarget[] layers = new TextureTarget[LEVELS];
    private static final int[] widths = new int[LEVELS];
    private static final int[] heights = new int[LEVELS];

    private static boolean dirty = true;
    private static boolean ready;
    private static long imageContext;
    private static int imageHandle;
    private static int imageTexture;
    private static int finalWidth;
    private static int finalHeight;
    private static float canvasWidth = 1.0F;
    private static float canvasHeight = 1.0F;

    private GlassBackdrop() {}

    /** Called once for every submitted GUI frame. */
    public static void invalidateFrame() {
        dirty = true;
        ready = false;
    }

    /** Set by NanoVGHelperImpl for every NanoVG frame so image patterns can cover the canvas. */
    public static void setCanvasSize(float width, float height) {
        if (width > 0.0F && height > 0.0F) {
            canvasWidth = width;
            canvasHeight = height;
        }
    }

    public static void reset() {
        deleteImage();
        for (int i = 0; i < LEVELS; i++) {
            if (layers[i] != null) {
                try {
                    layers[i].destroyBuffers();
                } catch (RuntimeException ignored) {
                }
                layers[i] = null;
            }
            widths[i] = 0;
            heights[i] = 0;
        }
        ready = false;
        dirty = true;
    }

    private static void deleteImage() {
        if (imageHandle != 0 && imageContext != 0) {
            try {
                NanoVG.nvgDeleteImage(imageContext, imageHandle);
            } catch (RuntimeException ignored) {
            }
        }
        imageHandle = 0;
        imageTexture = 0;
        imageContext = 0;
    }

    public static boolean isReady() {
        return ready && imageTexture > 0 && imageHandle != 0;
    }

    /** Captures the main target if this frame has not done so yet. */
    public static void captureIfNeeded() {
        if (!dirty) return;
        dirty = false;
        ready = false;

        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.level == null) return;
        RenderTarget main = mc.getMainRenderTarget();
        if (main == null || main.width <= 0 || main.height <= 0) return;

        GlStateStack.push();
        try {
            int w = main.width;
            int h = main.height;
            for (int i = 0; i < LEVELS; i++) {
                w = Math.max(1, w / 2);
                h = Math.max(1, h / 2);
                ensureLayer(i, w, h);
            }

            // Blits respect both scissor and color masks; make sure the whole target is copied.
            GL11C.glDisable(GL11C.GL_SCISSOR_TEST);
            GlStateManager._disableScissorTest();
            GL11C.glColorMask(true, true, true, true);
            GlStateManager._colorMask(true, true, true, true);
            GL11C.glDisable(GL11C.GL_DEPTH_TEST);

            int sourceFbo = OpenGlTargets.rawFramebuffer(main);
            int sourceWidth = main.width;
            int sourceHeight = main.height;

            for (int i = 0; i < LEVELS; i++) {
                int destinationFbo = OpenGlTargets.rawFramebuffer(layers[i]);
                GlStateManager._glBindFramebuffer(GL30C.GL_READ_FRAMEBUFFER, sourceFbo);
                GlStateManager._glBindFramebuffer(GL30C.GL_DRAW_FRAMEBUFFER, destinationFbo);
                GL30C.glBlitFramebuffer(
                    0, 0, sourceWidth, sourceHeight,
                    0, 0, widths[i], heights[i],
                    GL30C.GL_COLOR_BUFFER_BIT, GL30C.GL_LINEAR
                );
                sourceFbo = destinationFbo;
                sourceWidth = widths[i];
                sourceHeight = heights[i];
            }

            finalWidth = sourceWidth;
            finalHeight = sourceHeight;
            imageTexture = OpenGlTargets.colorTexture(layers[LEVELS - 1]);
            ready = imageTexture > 0;
        } catch (Throwable ignored) {
            ready = false;
        } finally {
            GlStateStack.pop();
        }
    }

    private static void ensureLayer(int index, int width, int height) {
        if (layers[index] == null) {
            layers[index] = new TextureTarget("Southside glass blur " + index, width, height, false);
        } else if (layers[index].width != width || layers[index].height != height) {
            layers[index].resize(width, height);
        }
        widths[index] = width;
        heights[index] = height;
        configureLinear(OpenGlTargets.colorTexture(layers[index]));
    }

    private static void configureLinear(int texture) {
        if (texture <= 0) return;
        int previous = GL11C.glGetInteger(GL11C.GL_TEXTURE_BINDING_2D);
        GL13C.glActiveTexture(GL13C.GL_TEXTURE0);
        GL11C.glBindTexture(GL11C.GL_TEXTURE_2D, texture);
        GL11C.glTexParameteri(GL11C.GL_TEXTURE_2D, GL11C.GL_TEXTURE_MIN_FILTER, GL11C.GL_LINEAR);
        GL11C.glTexParameteri(GL11C.GL_TEXTURE_2D, GL11C.GL_TEXTURE_MAG_FILTER, GL11C.GL_LINEAR);
        GL11C.glTexParameteri(GL11C.GL_TEXTURE_2D, GL11C.GL_TEXTURE_WRAP_S, GL13C.GL_CLAMP_TO_EDGE);
        GL11C.glTexParameteri(GL11C.GL_TEXTURE_2D, GL11C.GL_TEXTURE_WRAP_T, GL13C.GL_CLAMP_TO_EDGE);
        GL11C.glBindTexture(GL11C.GL_TEXTURE_2D, previous);
    }

    /**
     * Fills the current NanoVG path with the blurred screen image. The path has already
     * been flattened in device coordinates, so the transform is temporarily reset to map
     * the full canvas onto the image pattern.
     */
    public static boolean fill(long vg, float alpha) {
        if (!ready || imageTexture <= 0) return false;
        int current = currentTexture();
        if (current <= 0) return false;
        if (imageHandle == 0 || imageTexture != current || imageContext != vg) {
            syncImage(vg, current);
            if (imageHandle == 0) return false;
        }
        try (NVGPaint paint = NVGPaint.calloc()) {
            NanoVG.nvgSave(vg);
            try {
                NanoVG.nvgResetTransform(vg);
                NanoVG.nvgImagePattern(vg, 0.0F, 0.0F, canvasWidth, canvasHeight, 0.0F,
                    imageHandle, alpha, paint);
                NanoVG.nvgFillPaint(vg, paint);
                NanoVG.nvgFill(vg);
            } finally {
                NanoVG.nvgRestore(vg);
            }
            return true;
        }
    }

    private static int currentTexture() {
        return layers[LEVELS - 1] == null ? 0 : OpenGlTargets.colorTexture(layers[LEVELS - 1]);
    }

    private static void syncImage(long vg, int texture) {
        if (imageHandle != 0 && imageContext != 0) {
            try {
                NanoVG.nvgDeleteImage(imageContext, imageHandle);
            } catch (RuntimeException ignored) {
            }
        }
        imageHandle = 0;
        imageContext = 0;
        imageTexture = 0;
        if (texture <= 0) return;
        imageHandle = NanoVGGL3.nvglCreateImageFromHandle(vg, texture,
            Math.max(1, finalWidth), Math.max(1, finalHeight),
            NanoVGGL3.NVG_IMAGE_NODELETE | NVG_IMAGE_FLIPY);
        if (imageHandle != 0) {
            imageContext = vg;
            imageTexture = texture;
        }
    }
}
