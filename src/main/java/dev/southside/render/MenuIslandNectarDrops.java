package dev.southside.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/**
 * White nectar droplets that fall from the menu figure and then stay on the ground.
 *
 * <p>The vanilla falling-nectar particle dies the moment it lands, so the droplets are kept here
 * instead: they fall, settle on the first collision shape below them, and remain visible for a full
 * minute before fading out.
 */
public final class MenuIslandNectarDrops {
    private static final long REST_MILLIS = 60_000L;
    private static final double FALL_STEP = 0.055;
    private static final float DROP_SIZE = 0.032F;
    private static final float SPLAT_SIZE = 0.055F;
    private static final int DROP_ALPHA = 235;
    private static final int SPLAT_ALPHA = 190;
    private static final List<Drop> DROPS = new ArrayList<>();

    static {
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> tick());
        NeoForge.EVENT_BUS.addListener(MenuIslandNectarDrops::render);
    }

    private MenuIslandNectarDrops() {}

    public static void spawn(double x, double y, double z) {
        DROPS.add(new Drop(x, y, z));
    }

    public static void clear() {
        DROPS.clear();
    }

    private static void tick() {
        if (DROPS.isEmpty()) return;
        ClientLevel world = Minecraft.getInstance().level;
        long now = System.currentTimeMillis();
        Iterator<Drop> iterator = DROPS.iterator();
        while (iterator.hasNext()) {
            Drop drop = iterator.next();
            if (drop.resting) {
                if (now >= drop.expiresAt) iterator.remove();
                continue;
            }
            if (world == null) {
                iterator.remove();
                continue;
            }
            drop.y -= FALL_STEP;
            BlockPos below = BlockPos.containing(drop.x, drop.y - 0.001, drop.z);
            BlockState state = world.getBlockState(below);
            VoxelShape shape = state.getCollisionShape(world, below);
            if (!shape.isEmpty()) {
                drop.y = below.getY() + shape.max(Direction.Axis.Y) + 0.012;
                drop.resting = true;
                drop.expiresAt = now + REST_MILLIS;
                continue;
            }
            if (drop.y < world.getMinY() - 1.0) iterator.remove();
        }
    }

    private static void render(RenderLevelStageEvent.AfterEntities context) {
        if (DROPS.isEmpty()) return;
        MultiBufferSource consumers = net.minecraft.client.Minecraft.getInstance().renderBuffers().bufferSource();
        if (consumers == null) return;
        var camera = context.getLevelRenderState().cameraRenderState;
        Vec3 cameraPosition = camera.pos;
        Quaternionf rotation = camera.orientation;
        PoseStack matrices = context.getPoseStack();
        if (matrices == null) matrices = new PoseStack();
        VertexConsumer quads = consumers.getBuffer(net.minecraft.client.renderer.rendertype.RenderTypes.debugQuads());
        Matrix4f current = matrices.last().pose();
        boolean cameraAlreadyRemoved = Math.abs(current.m30() + cameraPosition.x) < 0.5
                && Math.abs(current.m31() + cameraPosition.y) < 0.5
                && Math.abs(current.m32() + cameraPosition.z) < 0.5;
        double offsetX = cameraAlreadyRemoved ? 0.0 : cameraPosition.x;
        double offsetY = cameraAlreadyRemoved ? 0.0 : cameraPosition.y;
        double offsetZ = cameraAlreadyRemoved ? 0.0 : cameraPosition.z;
        for (Drop drop : DROPS) {
            matrices.pushPose();
            matrices.translate(drop.x - offsetX, drop.y - offsetY, drop.z - offsetZ);
            if (drop.resting) {
                groundSplat(quads, matrices.last(), SPLAT_SIZE, SPLAT_ALPHA);
            } else {
                matrices.mulPose(rotation);
                billboard(quads, matrices.last(), DROP_SIZE, DROP_ALPHA);
            }
            matrices.popPose();
        }
    }

    private static void billboard(VertexConsumer quads, PoseStack.Pose entry, float size, int alpha) {
        vertex(quads, entry, -size, -size, 0.0F, alpha);
        vertex(quads, entry, size, -size, 0.0F, alpha);
        vertex(quads, entry, size, size, 0.0F, alpha);
        vertex(quads, entry, -size, size, 0.0F, alpha);
    }

    private static void groundSplat(VertexConsumer quads, PoseStack.Pose entry, float size, int alpha) {
        vertex(quads, entry, -size, 0.0F, -size, alpha);
        vertex(quads, entry, size, 0.0F, -size, alpha);
        vertex(quads, entry, size, 0.0F, size, alpha);
        vertex(quads, entry, -size, 0.0F, size, alpha);
    }

    private static void vertex(VertexConsumer quads, PoseStack.Pose entry, float x, float y, float z, int alpha) {
        quads.addVertex(entry, x, y, z).setColor(255, 255, 255, alpha);
    }

    private static final class Drop {
        final double x;
        double y;
        final double z;
        boolean resting;
        long expiresAt;

        Drop(double x, double y, double z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }
    }
}
