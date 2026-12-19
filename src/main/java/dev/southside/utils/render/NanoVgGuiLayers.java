package dev.southside.utils.render;

import com.mojang.blaze3d.ProjectionType;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import dev.southside.mixin.accessors.GuiGraphicsAccessor;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.gui.render.state.BlitRenderState;
import net.minecraft.client.renderer.CachedOrthoProjectionMatrixBuffer;
import net.minecraft.client.renderer.RenderPipelines;
import org.joml.Matrix3x2f;
import org.lwjgl.opengl.GL30C;

/** Captures immediate NanoVG output while keeping measurements and UI interaction synchronous. */
public final class NanoVgGuiLayers {
    private static final List<Layer> layers = new ArrayList<>();
    private static GuiGraphics graphics;
    private static boolean drawing;
    private static int used;
    private static CachedOrthoProjectionMatrixBuffer projection;
    private NanoVgGuiLayers() {}

    public static GuiGraphics begin(GuiGraphics context) {
        // The preceding GUI frame has consumed every submitted texture before reuse.
        while (layers.size() > Math.max(used, 8)) layers.removeLast().close();
        graphics = context;
        used = 0;
        GlassBackdrop.invalidateFrame();
        return context;
    }
    public static void end() { graphics = null; }

    public static void draw(Runnable action) {
        if (graphics == null || drawing) { action.run(); return; }
        var context = graphics;
        var window = Minecraft.getInstance().getWindow();
        int width = window.getWidth(), height = window.getHeight();
        if (used == layers.size()) layers.add(new Layer(width, height));
        var layer = layers.get(used);
        if (layer.target.width != width || layer.target.height != height) {
            layer.close(); layer = new Layer(width, height); layers.set(used, layer);
        }
        used++;
        var color = RenderSystem.outputColorTextureOverride;
        var depth = RenderSystem.outputDepthTextureOverride;
        GlassBackdrop.captureIfNeeded();
        GlStateStack.push();
        RenderSystem.backupProjectionMatrix();
        RenderSystem.getModelViewStack().pushMatrix();
        drawing = true;
        try {
            RenderSystem.outputColorTextureOverride = layer.target.getColorTextureView();
            RenderSystem.outputDepthTextureOverride = null;
            OpenGlTargets.bind(layer.target, true);
            com.mojang.blaze3d.opengl.GlStateManager._disableScissorTest();
            GL30C.glStencilMask(0xff);
            GL30C.glClearStencil(0);
            GL30C.glClearColor(0, 0, 0, 0);
            com.mojang.blaze3d.opengl.GlStateManager._colorMask(true, true, true, true);
            GL30C.glClear(GL30C.GL_COLOR_BUFFER_BIT | GL30C.GL_STENCIL_BUFFER_BIT);
            if (projection == null) projection = new CachedOrthoProjectionMatrixBuffer("Southside NanoVG", -1000, 1000, true);
            RenderSystem.getModelViewStack().identity();
            RenderSystem.setProjectionMatrix(projection.getBuffer(context.guiWidth(), context.guiHeight()), ProjectionType.ORTHOGRAPHIC);
            action.run();
        } finally {
            drawing = false;
            RenderSystem.outputColorTextureOverride = color;
            RenderSystem.outputDepthTextureOverride = depth;
            RenderSystem.getModelViewStack().popMatrix();
            RenderSystem.restoreProjectionMatrix();
            GlStateStack.pop();
        }
        context.nextStratum();
        var texture = TextureSetup.singleTexture(layer.target.getColorTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
        ((GuiGraphicsAccessor)context).southside$renderState().submitGuiElement(new BlitRenderState(
            RenderPipelines.GUI_TEXTURED_PREMULTIPLIED_ALPHA, texture, new Matrix3x2f(),
            0, 0, context.guiWidth(), context.guiHeight(), 0, 1, 1, 0, -1, context.peekScissorStack()));
        context.nextStratum();
    }

    public static void close() {
        end();
        layers.forEach(Layer::close); layers.clear(); used = 0;
        GlassBackdrop.reset();
        if (projection != null) { projection.close(); projection = null; }
    }
    private static final class Layer {
        final TextureTarget target;
        final int stencil;
        Layer(int width, int height) {
            int draw = GL30C.glGetInteger(GL30C.GL_DRAW_FRAMEBUFFER_BINDING);
            int read = GL30C.glGetInteger(GL30C.GL_READ_FRAMEBUFFER_BINDING);
            int renderbuffer = GL30C.glGetInteger(GL30C.GL_RENDERBUFFER_BINDING);
            target = new TextureTarget("Southside NanoVG layer", width, height, false);
            stencil = GL30C.glGenRenderbuffers();
            GL30C.glBindRenderbuffer(GL30C.GL_RENDERBUFFER, stencil);
            GL30C.glRenderbufferStorage(GL30C.GL_RENDERBUFFER, GL30C.GL_STENCIL_INDEX8, width, height);
            OpenGlTargets.bind(target, false);
            GL30C.glFramebufferRenderbuffer(GL30C.GL_FRAMEBUFFER, GL30C.GL_STENCIL_ATTACHMENT, GL30C.GL_RENDERBUFFER, stencil);
            GL30C.glBindRenderbuffer(GL30C.GL_RENDERBUFFER, renderbuffer);
            com.mojang.blaze3d.opengl.GlStateManager._glBindFramebuffer(GL30C.GL_DRAW_FRAMEBUFFER, draw);
            com.mojang.blaze3d.opengl.GlStateManager._glBindFramebuffer(GL30C.GL_READ_FRAMEBUFFER, read);
        }
        void close() { target.destroyBuffers(); GL30C.glDeleteRenderbuffers(stencil); }
    }
}
