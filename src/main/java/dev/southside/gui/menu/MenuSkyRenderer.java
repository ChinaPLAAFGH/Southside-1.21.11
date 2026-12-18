package dev.southside.gui.menu;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.Identifier;

/** Fixed daytime backdrop for the menu diorama; independent of worlds and camera input. */
public final class MenuSkyRenderer {
    private static final int SKY_TOP = 0xFF94B0C6;
    private static final int SKY_HORIZON = 0xFFC6D8E3;
    private static final int SKY_BOTTOM = 0xFFE1EBF0;
    private static final Identifier SUN = Identifier.withDefaultNamespace("textures/environment/celestial/sun.png");
    private static final com.mojang.blaze3d.pipeline.RenderPipeline SUN_LAYER =
            com.mojang.blaze3d.pipeline.RenderPipeline.builder(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath("southside", "pipeline/menu_sun"))
                    .withBlend(new com.mojang.blaze3d.pipeline.BlendFunction(
                            com.mojang.blaze3d.platform.SourceFactor.SRC_ALPHA,
                            com.mojang.blaze3d.platform.DestFactor.ONE)).build();

    // Each cloud is a union of rectangular slabs, measured on the same block-like grid.
    private static final int[][][] CLOUD_SHAPES = {
            {{0, 1, 12, 3}, {2, 0, 7, 1}, {7, 3, 11, 4}},
            {{0, 1, 14, 3}, {3, 0, 9, 1}, {1, 3, 6, 4}, {11, 0, 13, 1}},
            {{0, 1, 10, 3}, {1, 0, 5, 1}, {7, 0, 12, 2}, {4, 3, 8, 4}}
    };
    private static final Cloud[] CLOUDS = {
            new Cloud(0.12F, 0.12F, 0.90F, 0.85F, 0),
            new Cloud(0.52F, 0.08F, 1.10F, 0.75F, 1),
            new Cloud(0.94F, 0.27F, 1.25F, 1.00F, 2),
            new Cloud(0.31F, 0.28F, 0.85F, 0.65F, 2),
            new Cloud(0.68F, 0.37F, 0.65F, 0.50F, 0),
            new Cloud(0.09F, 0.46F, 0.55F, 0.40F, 1),
            new Cloud(0.99F, 0.49F, 0.45F, 0.35F, 0)
    };

    public void render(GuiGraphics context, int width, int height, float elapsedSeconds) {
        if (width <= 0 || height <= 0) return;

        int horizon = Math.max(1, Math.round(height * 0.72F));
        context.fillGradient(0, 0, width, horizon, SKY_TOP, SKY_HORIZON);
        context.fillGradient(0, horizon, width, height, SKY_HORIZON, SKY_BOTTOM);
        // Keep the old background -> additive sun -> clouds flush order in the deferred GUI.
        context.nextStratum();
        drawSun(context, width, height);
        context.nextStratum();
        float unit = Math.max(1, Math.min(width / 96F, height / 54F));
        float time = Float.isFinite(elapsedSeconds) ? Math.max(0, elapsedSeconds) : 0;
        for (Cloud cloud : CLOUDS) drawCloud(context, cloud, width, height, unit, time);
    }

    private static void drawSun(GuiGraphics context, int width, int height) {
        int size = Math.max(18, Math.round(Math.min(width * 0.12F, height * 0.21F)));
        int x = Math.round(width * 0.80F - size / 2F);
        int y = Math.round(height * 0.17F - size / 2F);
        // Vanilla sun.png has a black background: its celestial layer adds light without a black square.
        // The explicit 32x32 source region preserves the full texture when its GUI size changes.
        context.blit(SUN_LAYER, SUN, x, y, 0, 0, size, size, 32, 32, 32, 32);
    }

    private static void drawCloud(GuiGraphics context, Cloud cloud,
                                  int width, int height, float unit, float time) {
        float cell = unit * cloud.scale();
        float span = cell * 14;
        float margin = cell * 2;
        float cycle = width + span + margin * 2;
        float drift = time * cloud.speed() * unit * 0.08F;
        float x = (cloud.position() * cycle + drift) % cycle - span - margin;
        float y = height * cloud.height();
        int thickness = Math.max(1, Math.round(cell * 0.45F));
        boolean distant = cloud.scale() < 0.75F;
        int shade = distant ? 0xFFD0DEE7 : 0xFFCBD9E3;
        int face = distant ? 0xFFE0EAF0 : 0xFFEEF4F8;
        int[][] shape = CLOUD_SHAPES[cloud.shape()];

        // Draw all undersides first so adjacent slabs form one cloud, without internal seams.
        for (int[] slab : shape) drawSlab(context, slab, x, y + thickness, cell, shade);
        for (int[] slab : shape) drawSlab(context, slab, x, y, cell, face);
    }

    private static void drawSlab(GuiGraphics context, int[] slab,
                                 float x, float y, float cell, int color) {
        context.fill( Math.round(x + slab[0] * cell), Math.round(y + slab[1] * cell),
                Math.round(x + slab[2] * cell), Math.round(y + slab[3] * cell), color);
    }

    private record Cloud(float position, float height, float scale, float speed, int shape) {}
}
