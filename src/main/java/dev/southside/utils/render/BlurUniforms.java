package dev.southside.utils.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.southside.mixin.accessors.PostChainAccessor;
import dev.southside.mixin.accessors.PostPassAccessor;
import net.minecraft.client.renderer.PostChain;
import org.lwjgl.system.MemoryStack;

/** Updates the two Gaussian blur passes without rebuilding their pipelines each frame. */
public final class BlurUniforms {
    private BlurUniforms() {}
    public static void update(PostChain chain, float radius, float sampleRate) {
        var passes = ((PostChainAccessor)chain).southside$passes();
        try (var stack = MemoryStack.stackPush()) {
            for (int i = 0; i < passes.size(); i++) {
                var uniforms = ((PostPassAccessor)passes.get(i)).southside$customUniforms();
                var buffer = uniforms.get("BlurConfig");
                if (buffer == null) continue;
                var data = Std140Builder.onStack(stack, 32)
                    .putVec2(i % 2 == 0 ? 1 : 0, i % 2 == 0 ? 0 : 1)
                    .putFloat(radius).putFloat(1).putFloat(sampleRate).get();
                if ((buffer.usage() & GpuBuffer.USAGE_COPY_DST) == 0) {
                    var replacement = RenderSystem.getDevice().createBuffer(() -> "Southside animated blur",
                        GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, data);
                    uniforms.put("BlurConfig", replacement);
                    buffer.close();
                } else {
                    RenderSystem.getDevice().createCommandEncoder().writeToBuffer(buffer.slice(), data);
                }
            }
        }
    }
}
