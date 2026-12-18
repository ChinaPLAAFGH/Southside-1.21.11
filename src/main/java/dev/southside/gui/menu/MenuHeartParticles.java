package dev.southside.gui.menu;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Arrays;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/** Short-lived affection particles, anchored above the preview's projected head. */
final class MenuHeartParticles {
    private static final Identifier HEART_TEXTURE = Identifier.withDefaultNamespace("textures/particle/heart.png");
    private static final int HEARTS_PER_CLICK = 5;
    private final Heart[] particles = new Heart[24];
    private int next;

    void emit(long now) {
        for (int i = 0; i < HEARTS_PER_CLICK; i++) {
            // A bounded ring keeps repeated clicks from growing the particle count indefinitely.
            particles[next] = new Heart(now + i * 65L, 1250 + i * 75,
                    (i - 2) * 0.14F, 0.9F + (i % 3) * 0.18F, i * 1.7F,
                    0.85F + (i % 2) * 0.15F);
            next = (next + 1) % particles.length;
        }
    }

    void render(GuiGraphics context, long now, float anchorX, float anchorY, float unit) {
        boolean visible = false;
        for (int i = 0; i < particles.length; i++) {
            Heart heart = particles[i];
            if (heart == null) continue;
            long age = now - heart.started;
            if (age >= heart.lifetime) particles[i] = null;
            else if (age >= 0) visible = true;
        }
        if (!visible) return;

        for (Heart heart : particles) {
            if (heart == null) continue;
            long age = now - heart.started;
            if (age < 0) continue;
            float progress = age / (float) heart.lifetime;
            float appear = Mth.clamp(age / 120F, 0, 1);
            float fade = 1 - Mth.clamp((progress - 0.55F) / 0.45F, 0, 1);
            int alpha = Math.round(255 * appear * fade);
            if (alpha == 0) continue;
            float x = anchorX + unit * (heart.spread * (0.5F + progress)
                    + (float) Math.sin(progress * 5 + heart.phase) * 0.055F);
            float y = anchorY - unit * (0.12F + progress * heart.rise);
            float size = Mth.clamp(unit * 0.13F, 3, 10) * heart.size
                    * (0.6F + appear * 0.4F);
            drawHeart(context, x, y, size, (alpha << 24) | 0xFFFFFF);
        }
        // Finish in scene coordinates before the menu page applies its own viewport and scissor.
    }

    void clear() {
        Arrays.fill(particles, null);
        next = 0;
    }

    private static void drawHeart(GuiGraphics context, float x, float y, float size, int argb) {
        var matrices = context.pose();
        matrices.pushMatrix();
        try {
            matrices.translate(x - size, y - size);
            matrices.scale(size / 4F, size / 4F);
            // Use the complete vanilla particle texture with its original colors and alpha.
            context.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, HEART_TEXTURE,
                    0, 0, 0, 0, 8, 8, 8, 8, argb);
        } finally {
            matrices.popMatrix();
        }
    }

    private record Heart(long started, int lifetime, float spread, float rise, float phase, float size) {}
}
