package dev.southside.utils.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.io.IOException;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** The original flat, subdivided cloud strips, drawn through the current GPU pipeline. */
public final class BrokenCloudRenderer implements AutoCloseable {
    private static final float CELL_SIZE = 12.0F;
    private static final float SEGMENT_SIZE = 4.0F * CELL_SIZE;
    private static final Identifier CLOUDS = Identifier.withDefaultNamespace("textures/environment/clouds.png");
    private static final RenderPipeline PIPELINE = RenderPipeline.builder(RenderPipelines.MATRICES_FOG_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath("southside", "pipeline/broken_clouds"))
            .withVertexShader(Identifier.fromNamespaceAndPath("southside", "core/broken_clouds"))
            .withFragmentShader("core/rendertype_clouds")
            .withVertexFormat(DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS)
            .withBlend(BlendFunction.TRANSLUCENT).withCull(false).build();

    private int textureWidth;
    private int[] column;
    private GpuBuffer vertices;
    private int indexCount;
    private int cachedCenterZ = Integer.MIN_VALUE;
    private float cachedFarPlane = Float.NaN;

    public void reload(ResourceManager resources) {
        close();
        column = null;
        try (var stream = resources.open(CLOUDS); var image = NativeImage.read(stream)) {
            textureWidth = image.getWidth();
            column = new int[image.getHeight()];
            for (int z = 0; z < column.length; z++) {
                int color = image.getPixel(0, z);
                column[z] = ARGB.alpha(color) < 10 ? 0 : color;
            }
        } catch (IOException failure) {
            dev.southside.Southside.LOGGER.warn("Could not load the broken-cloud pattern", failure);
        }
    }

    public void render(int color, float cloudHeight, Vec3 camera, long ticks, float partialTick) {
        if (column == null) return;
        float drift = (float)(ticks % (textureWidth * 400L)) + partialTick;
        double x = camera.x + drift * 0.030000001F;
        double z = camera.z + 3.96F;
        z -= Mth.floor(z / (column.length * (double)CELL_SIZE)) * column.length * (double)CELL_SIZE;
        int centerZ = Mth.floor(z / CELL_SIZE);
        float offsetX = (float)(x - Math.floor(x / CELL_SIZE) * CELL_SIZE);
        float offsetZ = (float)(z - centerZ * CELL_SIZE);
        float farPlane = Minecraft.getInstance().gameRenderer.getDepthFar();
        if (centerZ != cachedCenterZ || Float.compare(farPlane, cachedFarPlane) != 0) {
            rebuild(centerZ, farPlane);
        }
        if (vertices == null || indexCount == 0) return;

        var transform = RenderSystem.getDynamicUniforms().writeTransform(
                RenderSystem.getModelViewMatrix(), ARGB.vector4fFromARGB32(color),
                new Vector3f(-offsetX, (float)(cloudHeight - camera.y), -offsetZ), new Matrix4f());
        var client = Minecraft.getInstance();
        var target = client.levelRenderer.getCloudsTarget();
        if (target == null) target = client.getMainRenderTarget();
        var indices = RenderSystem.getSequentialBuffer(VertexFormat.Mode.QUADS);
        var indexBuffer = indices.getBuffer(indexCount);
        try (var pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                () -> "Southside broken clouds", target.getColorTextureView(), OptionalInt.empty(),
                target.getDepthTextureView(), OptionalDouble.empty())) {
            pass.setPipeline(PIPELINE);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", transform);
            pass.setVertexBuffer(0, vertices);
            pass.setIndexBuffer(indexBuffer, indices.type());
            pass.drawIndexed(0, 0, indexCount, 1);
        }
    }

    private void rebuild(int centerZ, float farPlane) {
        close();
        cachedCenterZ = centerZ;
        cachedFarPlane = farPlane;
        int radius = Math.max(32, Mth.ceil(farPlane / CELL_SIZE));
        float stretch = Math.max(SEGMENT_SIZE * Mth.ceil(2.0F * farPlane / SEGMENT_SIZE), radius * CELL_SIZE);
        try (var memory = new ByteBufferBuilder(65536)) {
            var buffer = new BufferBuilder(memory, VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            for (int z = -radius; z <= radius; z++) {
                int cellColor = column[Math.floorMod(centerZ + z, column.length)];
                if (cellColor == 0) continue;
                float nearZ = z * CELL_SIZE;
                float farZ = nearZ + CELL_SIZE;
                for (float x = -stretch; x < stretch; x += SEGMENT_SIZE) {
                    float nextX = Math.min(x + SEGMENT_SIZE, stretch);
                    buffer.addVertex(x, 0, nearZ).setColor(cellColor);
                    buffer.addVertex(x, 0, farZ).setColor(cellColor);
                    buffer.addVertex(nextX, 0, farZ).setColor(cellColor);
                    buffer.addVertex(nextX, 0, nearZ).setColor(cellColor);
                }
            }
            var mesh = buffer.build();
            if (mesh != null) {
                try (mesh) {
                    indexCount = mesh.drawState().indexCount();
                    vertices = RenderSystem.getDevice().createBuffer(
                            () -> "Southside broken-cloud vertices", GpuBuffer.USAGE_VERTEX, mesh.vertexBuffer());
                }
            }
        }
    }

    @Override
    public void close() {
        if (vertices != null) { vertices.close(); vertices = null; }
        indexCount = 0;
        cachedCenterZ = Integer.MIN_VALUE;
        cachedFarPlane = Float.NaN;
    }
}
