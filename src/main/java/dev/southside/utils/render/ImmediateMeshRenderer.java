package dev.southside.utils.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.platform.DestFactor;
import com.mojang.blaze3d.platform.SourceFactor;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;

/** Draws effect geometry with explicit GPU state, using the active projection and output target. */
public final class ImmediateMeshRenderer {
    private record PipelineKey(VertexFormat format, VertexFormat.Mode mode, boolean textured, boolean depth, boolean additive) {}
    private record LayerKey(PipelineKey pipeline, Identifier texture) {}
    private static final Map<PipelineKey, RenderPipeline> PIPELINES = new HashMap<>();
    private static final Map<LayerKey, RenderType> LAYERS = new HashMap<>();

    private ImmediateMeshRenderer() {}

    public static void draw(MeshData mesh, Identifier texture, boolean depth, boolean additive) {
        if (mesh == null) return;
        var state = mesh.drawState();
        var key = new PipelineKey(state.format(), state.mode(), texture != null, depth, additive);
        var layer = LAYERS.computeIfAbsent(new LayerKey(key, texture), k -> {
            RenderPipeline pipeline = PIPELINES.computeIfAbsent(key, ImmediateMeshRenderer::pipeline);
            var setup = RenderSetup.builder(pipeline);
            if (texture != null) setup.withTexture("Sampler0", texture);
            return RenderType.create("southside_effect", setup.createRenderSetup());
        });
        WorldRenderBatch.prepareDrawTarget();
        layer.draw(mesh);
    }

    private static RenderPipeline pipeline(PipelineKey key) {
        var builder = RenderPipeline.builder(RenderPipelines.MATRICES_PROJECTION_SNIPPET)
                .withLocation(Identifier.fromNamespaceAndPath("southside", "pipeline/effect_" + PIPELINES.size()))
                .withVertexShader(key.textured ? "core/position_tex_color" : "core/position_color")
                .withFragmentShader(key.textured ? "core/position_tex_color" : "core/position_color")
                .withVertexFormat(key.format, key.mode).withCull(false).withDepthWrite(false)
                .withDepthTestFunction(key.depth ? DepthTestFunction.LEQUAL_DEPTH_TEST : DepthTestFunction.NO_DEPTH_TEST)
                .withBlend(key.additive ? new BlendFunction(SourceFactor.SRC_ALPHA, DestFactor.ONE) : BlendFunction.TRANSLUCENT);
        if (key.textured) builder.withSampler("Sampler0");
        return builder.build();
    }
}
