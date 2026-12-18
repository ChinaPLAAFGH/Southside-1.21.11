package dev.southside.gui.menu;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.particle.TerrainParticle;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Quaternionfc;

/** Vanilla terrain particles with menu-local collision and lighting instead of a ClientWorld. */
final class MenuBlockParticles {
    private static final int MAX_PARTICLES = 1024;
    private static final long TICK_MS = 50;
    private final Deque<SceneParticle> particles = new ArrayDeque<>();
    private final MenuDioramaRenderer landscape;
    private final Camera camera = new Camera();
    private EntityModelSet loadedModels;
    private long lastUpdate;
    private long remainder;

    MenuBlockParticles(MenuDioramaRenderer landscape) {
        this.landscape = landscape;
    }

    void emit(MenuDioramaRenderer.SceneBlock block, long now) {
        update(now);
        BlockState state = block.state();
        if (state.isAir() || !state.shouldSpawnTerrainParticles()) return;
        BlockPos pos = block.pos();
        // Same subdivision, spawn positions and velocities as ParticleManager.addBlockBreakParticles.
        block.outline().forAllBoxes((minX, minY, minZ, maxX, maxY, maxZ) -> {
            double sizeX = Math.min(1, maxX - minX);
            double sizeY = Math.min(1, maxY - minY);
            double sizeZ = Math.min(1, maxZ - minZ);
            int countX = Math.max(2, Mth.ceil(sizeX / 0.25));
            int countY = Math.max(2, Mth.ceil(sizeY / 0.25));
            int countZ = Math.max(2, Mth.ceil(sizeZ / 0.25));
            for (int x = 0; x < countX; x++) {
                for (int y = 0; y < countY; y++) {
                    for (int z = 0; z < countZ; z++) {
                        double fx = (x + 0.5) / countX;
                        double fy = (y + 0.5) / countY;
                        double fz = (z + 0.5) / countZ;
                        while (particles.size() >= MAX_PARTICLES) particles.removeFirst();
                        particles.addLast(new SceneParticle(landscape, state, pos,
                                pos.getX() + minX + fx * sizeX,
                                pos.getY() + minY + fy * sizeY,
                                pos.getZ() + minZ + fz * sizeZ,
                                fx - 0.5, fy - 0.5, fz - 0.5));
                    }
                }
            }
        });
    }

    void update(long now) {
        var models = Minecraft.getInstance().getEntityModels();
        if (models != loadedModels || Minecraft.getInstance().getOverlay() != null) {
            // Atlas sprites become invalid after a resource reload.
            clear();
            loadedModels = models;
        }
        if (lastUpdate != 0) remainder += Math.max(0, Math.min(250, now - lastUpdate));
        lastUpdate = now;
        while (remainder >= TICK_MS) {
            for (SceneParticle particle : particles) particle.tick();
            particles.removeIf(particle -> !particle.isAlive());
            remainder -= TICK_MS;
        }
    }

    void render(PoseStack matrices, MultiBufferSource consumers, Quaternionfc sceneRotation) {
        if (particles.isEmpty()) return;
        camera.rotation().set(sceneRotation).conjugate();
        VertexConsumer vertices = new SceneVertices(matrices.last(),
                consumers.getBuffer(MenuSceneLayers.PARTICLES));
        float tickDelta = remainder / (float) TICK_MS;
        for (SceneParticle particle : particles) particle.draw(vertices, camera, tickDelta);
    }

    void clear() {
        particles.clear();
        lastUpdate = 0;
        remainder = 0;
    }

    private static final class SceneParticle extends TerrainParticle {
        private final MenuDioramaRenderer landscape;
        private boolean resting;

        SceneParticle(MenuDioramaRenderer landscape, BlockState state, BlockPos pos,
                      double x, double y, double z, double vx, double vy, double vz) {
            // Vanilla's constructor supports worldless block colors, as block entity rendering does.
            super(null, x, y, z, vx, vy, vz, state, pos);
            this.landscape = landscape;
            hasPhysics = false;
        }

        void draw(VertexConsumer vertices, Camera camera, float delta) {
            var rotation = new org.joml.Quaternionf(camera.rotation());
            if (roll != 0) rotation.rotateZ(net.minecraft.util.Mth.lerp(delta, oRoll, roll));
            float px = (float)net.minecraft.util.Mth.lerp(delta, xo, x);
            float py = (float)net.minecraft.util.Mth.lerp(delta, yo, y);
            float pz = (float)net.minecraft.util.Mth.lerp(delta, zo, z);
            float size = getQuadSize(delta);
            float[][] corners = {{-1,-1,getU1(),getV1()}, {-1,1,getU1(),getV0()},
                    {1,1,getU0(),getV0()}, {1,-1,getU0(),getV1()}};
            for (float[] corner : corners) {
                var v = new org.joml.Vector3f(corner[0], corner[1], 0).rotate(rotation).mul(size).add(px, py, pz);
                vertices.addVertex(v.x, v.y, v.z).setUv(corner[2], corner[3])
                        .setColor(rCol, gCol, bCol, alpha).setLight(getLightColor(delta));
            }
        }

        @Override
        public int getLightColor(float tickDelta) {
            return LightTexture.FULL_BRIGHT;
        }

        @Override
        public void move(double dx, double dy, double dz) {
            if (resting) return;
            AABB bounds = getBoundingBox();
            List<VoxelShape> shapes = landscape.collisionShapes();
            double originalX = dx, originalY = dy, originalZ = dz;
            // Vanilla resolves Y first, then the larger horizontal displacement.
            dy = Shapes.collide(Direction.Axis.Y, bounds, shapes, dy);
            if (dy != 0) bounds = bounds.move(0, dy, 0);
            boolean zFirst = Math.abs(dx) < Math.abs(dz);
            if (zFirst) {
                dz = Shapes.collide(Direction.Axis.Z, bounds, shapes, dz);
                if (dz != 0) bounds = bounds.move(0, 0, dz);
            }
            dx = Shapes.collide(Direction.Axis.X, bounds, shapes, dx);
            if (!zFirst) {
                if (dx != 0) bounds = bounds.move(dx, 0, 0);
                dz = Shapes.collide(Direction.Axis.Z, bounds, shapes, dz);
            }
            super.move(dx, dy, dz);
            resting = Math.abs(originalY) >= 1.0E-5 && Math.abs(dy) < 1.0E-5;
            onGround = originalY != dy && originalY < 0;
            if (originalX != dx) xd = 0;
            if (originalZ != dz) zd = 0;
        }
    }

    /** Keep vanilla billboard geometry/UVs; only transform its vertices into the GUI scene. */
    private record SceneVertices(PoseStack.Pose entry, VertexConsumer delegate) implements VertexConsumer {
        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            delegate.addVertex(entry, x, y, z);
            return this;
        }

        @Override
        public VertexConsumer setColor(int color) { delegate.setColor(color); return this; }

        @Override
        public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            delegate.setColor(red, green, blue, alpha);
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            delegate.setUv(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            delegate.setUv1(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            delegate.setUv2(u, v);
            return this;
        }

        @Override
        public VertexConsumer setLineWidth(float width) { delegate.setLineWidth(width); return this; }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            delegate.setNormal(entry, x, y, z);
            return this;
        }
    }
}
