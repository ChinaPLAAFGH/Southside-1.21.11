package dev.southside.utils.render;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.opengl.GlDevice;
import com.mojang.blaze3d.opengl.GlTexture;
import com.mojang.blaze3d.opengl.GlTextureView;
import com.mojang.blaze3d.opengl.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.blaze3d.validation.ValidationGpuDevice;
import net.neoforged.neoforge.client.blaze3d.validation.ValidationGpuTexture;
import net.neoforged.neoforge.client.blaze3d.validation.ValidationGpuTextureView;
import org.lwjgl.opengl.GL30C;

/** Bridges the client's raw OpenGL effects to Minecraft's GPU-owned attachments. */
public final class OpenGlTargets {
    private OpenGlTargets() {}
    private static GlTexture glTexture(GpuTexture texture) {
        while (texture instanceof ValidationGpuTexture wrapper) texture = wrapper.getRealTexture();
        return (GlTexture) texture;
    }
    private static GlTextureView glTextureView(GpuTextureView view) {
        while (view instanceof ValidationGpuTextureView wrapper) view = wrapper.getRealTextureView();
        return (GlTextureView) view;
    }
    private static GlDevice glDevice() {
        GpuDevice device = RenderSystem.getDevice();
        while (device instanceof ValidationGpuDevice wrapper) device = wrapper.getRealDevice();
        return (GlDevice) device;
    }
    public static int textureId(GpuTexture texture) { return texture == null ? 0 : glTexture(texture).glId(); }
    public static int colorTexture(RenderTarget target) {
        return target instanceof OpenGlFramebuffer own ? own.colorTextureId : textureId(target.getColorTexture());
    }
    public static int depthTexture(RenderTarget target) {
        return target instanceof OpenGlFramebuffer own ? own.depthBufferId : textureId(target.getDepthTexture());
    }
    public static int framebuffer(RenderTarget target) {
        if (target instanceof OpenGlFramebuffer own) return own.frameBufferId;
        GpuTextureView color = target.getColorTextureView();
        GpuTexture depth = target.getDepthTexture();
        if (target == Minecraft.getInstance().getMainRenderTarget() && RenderSystem.outputColorTextureOverride != null) {
            color = RenderSystem.outputColorTextureOverride;
            depth = RenderSystem.outputDepthTextureOverride == null ? null : RenderSystem.outputDepthTextureOverride.texture();
        }
        return glTextureView(color).getFbo(glDevice().directStateAccess(), depth == null ? null : glTexture(depth));
    }
    /** The framebuffer a target was created with, ignoring any in-flight output color override. */
    public static int rawFramebuffer(RenderTarget target) {
        if (target instanceof OpenGlFramebuffer own) return own.frameBufferId;
        GpuTextureView color = target.getColorTextureView();
        GpuTexture depth = target.getDepthTexture();
        return glTextureView(color).getFbo(glDevice().directStateAccess(), depth == null ? null : glTexture(depth));
    }
    public static void bind(RenderTarget target, boolean viewport) {
        GlStateManager._glBindFramebuffer(GL30C.GL_FRAMEBUFFER, framebuffer(target));
        if (viewport) {
            var override = RenderSystem.outputColorTextureOverride;
            boolean overridden = target == Minecraft.getInstance().getMainRenderTarget() && override != null;
            GlStateManager._viewport(0, 0, overridden ? override.texture().getWidth(0) : target.width,
                    overridden ? override.texture().getHeight(0) : target.height);
        }
    }
    public static void clear(RenderTarget target) {
        if (target instanceof OpenGlFramebuffer own) { own.clear(); return; }
        var encoder = RenderSystem.getDevice().createCommandEncoder();
        if (target.useDepth) encoder.clearColorAndDepthTextures(target.getColorTexture(), 0, target.getDepthTexture(), 1.0);
        else encoder.clearColorTexture(target.getColorTexture(), 0);
    }
}
