package dev.southside.utils.render;

import com.mojang.blaze3d.ProjectionType;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.southside.mixin.accessors.GuiGraphicsAccessor;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.gui.render.state.pip.PictureInPictureRenderState;
import net.minecraft.client.renderer.CachedOrthoProjectionMatrixBuffer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.neoforged.neoforge.client.event.RegisterPictureInPictureRenderersEvent;

/** Keeps custom GL and NanoVG drawing in the same deferred composition as vanilla widgets. */
public final class DeferredGuiLayer {
    private DeferredGuiLayer() {}

    public static void register(RegisterPictureInPictureRenderersEvent event) {
        event.register(State.class, Renderer::new);
    }

    public static void submit(GuiGraphics graphics, Consumer<MultiBufferSource.BufferSource> draw) {
        var window = Minecraft.getInstance().getWindow();
        submit(graphics, 0, 0, window.getGuiScaledWidth(), window.getGuiScaledHeight(), draw);
    }

    /** Draws in local coordinates into an offscreen texture covering only the supplied GUI bounds. */
    public static void submit(GuiGraphics graphics, int x, int y, int width, int height,
                              Consumer<MultiBufferSource.BufferSource> draw) {
        if (width <= 0 || height <= 0) return;
        var state = new State(x, y, x + width, y + height, draw);
        ((GuiGraphicsAccessor)graphics).southside$renderState().submitPicturesInPictureState(state);
    }

    public record State(int x0, int y0, int x1, int y1, Consumer<MultiBufferSource.BufferSource> draw)
            implements PictureInPictureRenderState {
        public float scale() { return 1; }
        public ScreenRectangle scissorArea() { return null; }
        public ScreenRectangle bounds() { return new ScreenRectangle(x0, y0, x1 - x0, y1 - y0); }
    }

    private static final class Renderer extends PictureInPictureRenderer<State> {
        private final CachedOrthoProjectionMatrixBuffer projection =
                new CachedOrthoProjectionMatrixBuffer("Southside GUI layer", -1000, 1000, true);
        private Renderer(MultiBufferSource.BufferSource buffers) { super(buffers); }
        public Class<State> getRenderStateClass() { return State.class; }
        protected String getTextureLabel() { return "Southside GUI layer"; }
        protected void renderToTexture(State state, PoseStack ignored) {
            GlStateStack.push();
            RenderSystem.getModelViewStack().pushMatrix();
            try {
                RenderSystem.getModelViewStack().identity();
                RenderSystem.setProjectionMatrix(projection.getBuffer(state.x1() - state.x0(), state.y1() - state.y0()), ProjectionType.ORTHOGRAPHIC);
                OpenGlTargets.bind(Minecraft.getInstance().getMainRenderTarget(), true);
                state.draw().accept(bufferSource);
                bufferSource.endBatch();
            } finally {
                RenderSystem.getModelViewStack().popMatrix();
                GlStateStack.pop();
            }
        }
        public void close() { super.close(); projection.close(); }
    }
}
