package dev.southside.mixin.accessors;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.texture.SkinTextureDownloader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Reuse vanilla's legacy skin layout and opacity conversion for local NEL PNGs. */
@Mixin(SkinTextureDownloader.class)
public interface PlayerSkinTextureDownloaderAccessor {
    @Invoker("processLegacySkin")
    static NativeImage southside$remapTexture(NativeImage image, String name) {
        throw new AssertionError();
    }
}
