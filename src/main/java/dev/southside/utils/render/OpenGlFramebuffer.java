package dev.southside.utils.render;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.opengl.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import org.lwjgl.opengl.GL30C;

/** Owned render target used by stencil capture and multisample effects. */
public abstract class OpenGlFramebuffer extends RenderTarget {
    public int frameBufferId = -1;
    public int colorTextureId = -1;
    public int depthBufferId = -1;
    public int viewWidth;
    public int viewHeight;
    private float red, green, blue, alpha;

    protected OpenGlFramebuffer(boolean depth) { super("Southside effect", depth); }
    public void setClearColor(float r, float g, float b, float a) { red=r; green=g; blue=b; alpha=a; }
    public void bindWrite(boolean viewport) { OpenGlTargets.bind(this, viewport); }
    public void unbindWrite() { GlStateManager._glBindFramebuffer(GL30C.GL_FRAMEBUFFER, 0); }
    public void unbindRead() { GlStateManager._bindTexture(0); }
    public int getColorTextureId() { return colorTextureId; }
    public int getDepthTextureId() { return depthBufferId; }
    public void checkStatus() {
        int status = GL30C.glCheckFramebufferStatus(GL30C.GL_FRAMEBUFFER);
        if (status != GL30C.GL_FRAMEBUFFER_COMPLETE) throw new IllegalStateException("Incomplete effect framebuffer: 0x"+Integer.toHexString(status));
    }
    public void clear() {
        RenderSystem.assertOnRenderThread();
        int previous = GlStateManager.getFrameBuffer(GL30C.GL_FRAMEBUFFER);
        float[] color = new float[4]; GL30C.glGetFloatv(GL30C.GL_COLOR_CLEAR_VALUE, color);
        GlStateManager._glBindFramebuffer(GL30C.GL_FRAMEBUFFER, frameBufferId);
        GL30C.glClearColor(red, green, blue, alpha);
        GL30C.glClear(GL30C.GL_COLOR_BUFFER_BIT | (useDepth ? GL30C.GL_DEPTH_BUFFER_BIT : 0));
        GL30C.glClearColor(color[0],color[1],color[2],color[3]);
        GlStateManager._glBindFramebuffer(GL30C.GL_FRAMEBUFFER, previous);
    }
}
