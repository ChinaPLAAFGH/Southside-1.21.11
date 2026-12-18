package dev.southside.gui.menu;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.Identifier;

/** All parts of the diorama share its color/depth output, including GUI texture overrides. */
final class MenuSceneLayers {
    static final RenderType BLOCKS = RenderType.create("southside_menu_blocks",
            RenderSetup.builder(RenderPipelines.ENTITY_CUTOUT_NO_CULL)
                    .withTexture("Sampler0", TextureAtlas.LOCATION_BLOCKS)
                    .useLightmap().useOverlay().bufferSize(262144).createRenderSetup());

    static final RenderType OUTLINE = RenderType.create("southside_menu_block_outline",
            RenderSetup.builder(RenderPipelines.SECONDARY_BLOCK_OUTLINE).createRenderSetup());

    private static final RenderPipeline PARTICLE_PIPELINE = RenderPipeline.builder(RenderPipelines.PARTICLE_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath("southside", "pipeline/menu_particles"))
            .withBlend(BlendFunction.TRANSLUCENT).withCull(false)
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST).withDepthWrite(true).build();
    static final RenderType PARTICLES = RenderType.create("southside_menu_block_particles",
            RenderSetup.builder(PARTICLE_PIPELINE).withTexture("Sampler0", TextureAtlas.LOCATION_BLOCKS)
                    .useLightmap().bufferSize(65536).sortOnUpload().createRenderSetup());

    private static final RenderPipeline SHADOW_PIPELINE = RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath("southside", "pipeline/menu_shadow"))
            .withCull(false).withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST).withDepthWrite(false).build();
    static final RenderType SHADOW = RenderType.create("southside_menu_shadow",
            RenderSetup.builder(SHADOW_PIPELINE).bufferSize(4096).createRenderSetup());

    private MenuSceneLayers() {}
}
