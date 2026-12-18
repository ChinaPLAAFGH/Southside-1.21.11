package dev.southside.gui.menu;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Util;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;

/** Coordinates the menu's sky, miniature landscape and interactive player preview. */
public final class MenuScene {
    public static final MenuScene INSTANCE = new MenuScene();
    private static final Vector3f SUN_LIGHT = new Vector3f(0.55F, -0.85F, 0.8F).normalize();
    private static final Vector3f SKY_LIGHT = new Vector3f(-0.7F, 0.15F, -0.8F).normalize();
    private static final float MAX_UNIT_HEIGHT = 0.074F;
    private static final float MAX_UNIT_WIDTH = 0.050F;
    private static final Quaternionf SCENE_ROTATION = Axis.XP.rotationDegrees(12)
            .mul(Axis.YP.rotationDegrees(-25));

    private final MenuSkyRenderer sky = new MenuSkyRenderer();
    private final MenuDioramaRenderer landscape = new MenuDioramaRenderer();
    private final MenuBlockParticles blockParticles = new MenuBlockParticles(landscape);
    private final MenuPlayerPreview player = new MenuPlayerPreview();
    private final Matrix4f inverseScene = new Matrix4f();
    private final long epoch = Util.getMillis();
    private long lastFrame;
    private boolean sceneValid;
    private boolean blockPointerCaptured;

    private MenuScene() {}

    public void render(GuiGraphics context, float mouseX, float mouseY, boolean pointerInScene) {
        sceneValid = false;
        var window = Minecraft.getInstance().getWindow();
        int width = window.getGuiScaledWidth();
        int height = window.getGuiScaledHeight();
        if (width <= 0 || height <= 0) {
            player.releasePointer();
            blockPointerCaptured = false;
            blockParticles.clear();
            return;
        }
        long now = Util.getMillis();
        float time = (now - epoch) / 1000F;
        float dt = lastFrame == 0 ? 0 : Math.min(0.05F, (now - lastFrame) / 1000F);
        lastFrame = now;

        player.update(mouseX, mouseY, true, now, dt);
        blockParticles.update(now);
        sky.render(context, width, height, time);
        // Fit both the oak canopy and the island's tapered underside beside the page.
        float unit = Math.min(height * MAX_UNIT_HEIGHT, width * MAX_UNIT_WIDTH);
        dev.southside.utils.render.DeferredGuiLayer.submit(context, consumers ->
                renderDiorama(consumers, width, height, time, now, unit, mouseX, mouseY, pointerInScene));
        player.renderEffects(context, now);
    }

    private com.mojang.blaze3d.buffers.GpuBuffer sceneLights;

    private void renderDiorama(net.minecraft.client.renderer.MultiBufferSource.BufferSource consumers,
                               int width, int height, float time, long now, float unit,
                               float mouseX, float mouseY, boolean pointerInScene) {
        var previousLights = RenderSystem.getShaderLights();
        if (sceneLights == null) {
            try (var stack = org.lwjgl.system.MemoryStack.stackPush()) {
                var data = com.mojang.blaze3d.buffers.Std140Builder.onStack(stack, Lighting.UBO_SIZE)
                        .putVec3(SUN_LIGHT).putVec3(SKY_LIGHT).get();
                sceneLights = RenderSystem.getDevice().createBuffer(() -> "Southside scene lighting",
                        com.mojang.blaze3d.buffers.GpuBuffer.USAGE_UNIFORM, data);
            }
        }
        RenderSystem.setShaderLights(sceneLights.slice());
        PoseStack matrices = new PoseStack();
        try {
            matrices.translate(width * 0.75F, height * 0.60F, 120);
            matrices.scale(unit, -unit, unit);
            matrices.mulPose(SCENE_ROTATION);
            inverseScene.set(matrices.last().pose()).invert();
            sceneValid = inverseScene.isFinite();
            landscape.render(matrices, consumers);
            player.render(matrices, consumers, time, now, unit);
            consumers.endBatch();
            landscape.renderShadows(matrices, consumers, player.visibility());
            consumers.endBatch();
            MenuDioramaRenderer.Hit selected = pointerInScene ? pickBlock(mouseX, mouseY) : null;
            if (selected != null) {
                // New lines pipeline has no legacy 255/256 view-space shrink.
                matrices.pushPose();
                matrices.translate(0, 0, 0.002F);
                landscape.renderOutline(matrices, consumers, selected.block());
                consumers.endBatch();
                matrices.popPose();
            }
            blockParticles.render(matrices, consumers, SCENE_ROTATION);
            consumers.endBatch();
        } finally {
            RenderSystem.setShaderLights(previousLights);
        }
    }

    public boolean mouseClicked(double x, double y, int button) {
        if (button != 0 || !sceneValid) return false;
        MenuDioramaRenderer.Hit selected = pickBlock(x, y);
        if (selected != null && landscape.remove(selected.block())) {
            blockParticles.emit(selected.block(), Util.getMillis());
            blockPointerCaptured = true;
            return true;
        }
        return player.mouseClicked(x, y, button);
    }

    private MenuDioramaRenderer.Hit pickBlock(double x, double y) {
        if (!sceneValid) return null;
        var hit = landscape.pick(MenuPointerRay.fromScreen(inverseScene, x, y));
        // A visible body part wins over a block behind it; empty space between limbs remains clickable.
        return hit != null && hit.fraction() < player.hitFraction(x, y) ? hit : null;
    }

    public boolean mouseDragged(double deltaX, double deltaY) {
        if (blockPointerCaptured) return true;
        return player.mouseDragged(deltaX, deltaY);
    }

    public boolean mouseReleased(int button) {
        if (button == 0 && blockPointerCaptured) {
            blockPointerCaptured = false;
            return true;
        }
        return player.mouseReleased(button);
    }

    public void releasePointer() {
        player.releasePointer();
        sceneValid = false;
        blockPointerCaptured = false;
        blockParticles.clear();
        // Each visit starts with a complete decorative island; no real world is ever modified.
        landscape.reset();
        lastFrame = 0;
    }
}
