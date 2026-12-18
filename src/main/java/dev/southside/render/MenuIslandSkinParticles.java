package dev.southside.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import net.minecraft.client.Camera;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/**
 * Little crumbs of the menu figure's own skin.
 *
 * <p>Vanilla particles can only sample the shared particle atlas, so they cannot show a player skin.
 * These are drawn directly with the entity render layer of the skin texture instead: camera facing
 * quads that sample the hip area of both legs, where the double-layer (pants) texture sits.
 */
public final class MenuIslandSkinParticles {
    /** Top-left corners of the skirt patches on a 64x64 skin: the lower body front and back. */
    private static final int[][] SKIRT_PATCHES = {{20, 24}, {32, 24}};
    private static final int PATCH = 8;
    private static final float TEXTURE_SIZE = 64.0F;
    private static final List<Gib> GIBS = new ArrayList<>();
    private static Identifier texture;

    static {
        NeoForge.EVENT_BUS.addListener(MenuIslandSkinParticles::render);
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> tick());
    }

    private MenuIslandSkinParticles() {}

    public static void emit(Identifier skinTexture, double x, double y, double z) {
        texture = skinTexture;
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int i = 0; i < 12; i++) {
            int[] patch = SKIRT_PATCHES[random.nextInt(SKIRT_PATCHES.length)];
            GIBS.add(new Gib(
                    x + (random.nextDouble() - 0.5) * 0.36,
                    y + (random.nextDouble() - 0.5) * 0.26,
                    z + (random.nextDouble() - 0.5) * 0.36,
                    (random.nextDouble() - 0.5) * 0.12,
                    random.nextDouble() * 0.12 + 0.03,
                    (random.nextDouble() - 0.5) * 0.12,
                    14 + random.nextInt(12),
                    0.030F + random.nextFloat() * 0.022F,
                    patch[0] + random.nextInt(PATCH - 2),
                    patch[1] + random.nextInt(PATCH - 2)));
        }
    }

    private static void tick() {
        if (GIBS.isEmpty()) return;
        Iterator<Gib> iterator = GIBS.iterator();
        while (iterator.hasNext()) {
            Gib gib = iterator.next();
            gib.x += gib.vx;
            gib.y += gib.vy;
            gib.z += gib.vz;
            gib.vy -= 0.014;
            if (--gib.life <= 0) iterator.remove();
        }
        if (GIBS.isEmpty()) texture = null;
    }

    private static void render(RenderLevelStageEvent.AfterEntities context) {
        if (GIBS.isEmpty() || texture == null) return;
        MultiBufferSource consumers = net.minecraft.client.Minecraft.getInstance().renderBuffers().bufferSource();
        if (consumers == null) return;
        var camera = context.getLevelRenderState().cameraRenderState;
        Vec3 cameraPosition = camera.pos;
        Quaternionf rotation = camera.orientation;
        PoseStack matrices = context.getPoseStack();
        if (matrices == null) matrices = new PoseStack();
        VertexConsumer vertices = consumers.getBuffer(net.minecraft.client.renderer.rendertype.RenderTypes.entityCutout(texture));
        int light = LightTexture.FULL_BRIGHT;
        // Fabric hands over the entity pass matrix: normally identity (camera at the origin), but be
        // tolerant of a stack that already carries the -camera translation.
        Matrix4f current = matrices.last().pose();
        boolean cameraAlreadyRemoved = Math.abs(current.m30() + cameraPosition.x) < 0.5
                && Math.abs(current.m31() + cameraPosition.y) < 0.5
                && Math.abs(current.m32() + cameraPosition.z) < 0.5;
        double offsetX = cameraAlreadyRemoved ? 0.0 : cameraPosition.x;
        double offsetY = cameraAlreadyRemoved ? 0.0 : cameraPosition.y;
        double offsetZ = cameraAlreadyRemoved ? 0.0 : cameraPosition.z;
        for (Gib gib : GIBS) {
            matrices.pushPose();
            matrices.translate(gib.x - offsetX, gib.y - offsetY, gib.z - offsetZ);
            matrices.mulPose(rotation);
            PoseStack.Pose entry = matrices.last();
            float size = gib.size;
            float u0 = gib.u / TEXTURE_SIZE;
            float u1 = (gib.u + 2) / TEXTURE_SIZE;
            float v0 = gib.v / TEXTURE_SIZE;
            float v1 = (gib.v + 2) / TEXTURE_SIZE;
            quad(vertices, entry, size, u0, v0, u1, v1, light);
            matrices.popPose();
        }
    }

    private static void quad(VertexConsumer vertices, PoseStack.Pose entry, float size,
                             float u0, float v0, float u1, float v1, int light) {
        addVertex(vertices, entry, -size, -size, u0, v1, light);
        addVertex(vertices, entry, size, -size, u1, v1, light);
        addVertex(vertices, entry, size, size, u1, v0, light);
        addVertex(vertices, entry, -size, size, u0, v0, light);
    }

    private static void addVertex(VertexConsumer vertices, PoseStack.Pose entry, float x, float y,
                                  float u, float v, int light) {
        vertices.addVertex(entry, x, y, 0.0F)
                .setColor(255, 255, 255, 255)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(entry, 0.0F, 0.0F, 1.0F);
    }

    private static final class Gib {
        double x;
        double y;
        double z;
        double vx;
        double vy;
        double vz;
        int life;
        final float size;
        final int u;
        final int v;

        Gib(double x, double y, double z, double vx, double vy, double vz, int life, float size, int u, int v) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.vx = vx;
            this.vy = vy;
            this.vz = vz;
            this.life = life;
            this.size = size;
            this.u = u;
            this.v = v;
        }
    }
}
