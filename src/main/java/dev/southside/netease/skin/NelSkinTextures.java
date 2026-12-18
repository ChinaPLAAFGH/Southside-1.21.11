package dev.southside.netease.skin;

import com.mojang.blaze3d.platform.NativeImage;
import dev.southside.mixin.accessors.PlayerSkinTextureDownloaderAccessor;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URI;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerSkin;

/** Session-owned local textures, downloaded directly from the NetEase CDN. */
final class NelSkinTextures implements AutoCloseable {
    record Texture(Identifier id, net.minecraft.world.entity.player.PlayerModelType model) { }

    private final ConcurrentHashMap<NeteaseSkinLookup.Skin, CompletableFuture<Texture>> downloads = new ConcurrentHashMap<>();
    private final AtomicBoolean closed = new AtomicBoolean();
    // Only accessed on the render thread, including close's cleanup task.
    private final Set<Identifier> registered = new HashSet<>();

    /** Called on a bounded lookup worker. Concurrent requests for a skin share one download. */
    CompletableFuture<Texture> load(NeteaseSkinLookup.Skin skin, NeteaseSkinLookup.Credentials credentials,
            BooleanSupplier active) {
        if (closed.get() || !active.getAsBoolean()) return CompletableFuture.failedFuture(new CancellationException());
        CompletableFuture<Texture> existing = downloads.get(skin);
        if (existing != null) return existing;
        if (downloads.size() >= 1024)
            return CompletableFuture.failedFuture(new IOException("Too many skin textures in this NEL session"));
        CompletableFuture<Texture> result = new CompletableFuture<>();
        existing = downloads.putIfAbsent(skin, result);
        if (existing != null) return existing;
        result.whenComplete((value, error) -> { if (error != null) downloads.remove(skin, result); });
        NativeImage image = null;
        try {
            checkActive(active);
            URI url = NeteaseSkinLookup.downloadUrl(credentials, skin.id());
            byte[] png = download(url, active);
            checkActive(active);
            image = decode(png, skin.id());
            NativeImage ready = image;
            Minecraft.getInstance().execute(() -> upload(skin, ready, active, result));
            image = null; // The render task now owns the image.
        } catch (Exception error) {
            if (error instanceof InterruptedException) Thread.currentThread().interrupt();
            result.completeExceptionally(error);
        } finally {
            if (image != null) image.close();
        }
        return result;
    }

    private void checkActive(BooleanSupplier active) {
        if (closed.get() || !active.getAsBoolean()) throw new CancellationException("NEL skin session closed");
    }

    private byte[] download(URI uri, BooleanSupplier active) throws IOException, InterruptedException {
        for (int redirect = 0; redirect <= 3; redirect++) {
            checkActive(active);
            String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
            if (!(host.endsWith(".netease.com") || host.endsWith(".nosdn.127.net"))
                    || uri.getUserInfo() != null || uri.getPort() != -1
                    || !("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme())))
                throw new IOException("Unexpected NetEase skin CDN URL");
            if ("http".equalsIgnoreCase(uri.getScheme())) uri = URI.create("https" + uri.toString().substring(4));
            var response = SkinHttp.send(SkinHttp.request(uri).GET().build(), 4 * 1024 * 1024);
            if (response.statusCode() >= 300 && response.statusCode() < 400) {
                String location = response.headers().firstValue("Location").orElseThrow(() -> new IOException("Empty skin redirect"));
                uri = uri.resolve(location);
            } else {
                if (response.statusCode() != 200) throw new IOException("NetEase skin download returned HTTP " + response.statusCode());
                return response.body();
            }
        }
        throw new IOException("Too many skin CDN redirects");
    }

    private static NativeImage decode(byte[] png, String skinId) throws IOException {
        try (var input = new MemoryCacheImageInputStream(new ByteArrayInputStream(png))) {
            var readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) throw new IOException("NetEase skin is not a supported PNG");
            var reader = readers.next();
            try {
                if (!"png".equalsIgnoreCase(reader.getFormatName())) throw new IOException("NetEase skin is not a PNG");
                reader.setInput(input);
                int width = reader.getWidth(0), height = reader.getHeight(0);
                if (width < 64 || width > 2048 || width % 64 != 0 || !(height == width || height * 2 == width))
                    throw new IOException("Unsupported skin dimensions: " + width + "x" + height);
                BufferedImage source = reader.read(0);
                NativeImage image = new NativeImage(64, height == width ? 64 : 32, false);
                try {
                    int scale = width / 64;
                    for (int y = 0; y < image.getHeight(); y++)
                        for (int x = 0; x < 64; x++)
                            image.setPixel(x, y, source.getRGB(x * scale, y * scale));
                    // This also converts 64x32 skins and enforces vanilla's base-layer opacity.
                    return PlayerSkinTextureDownloaderAccessor.southside$remapTexture(image, "NEL skin " + skinId);
                } catch (RuntimeException | Error failure) {
                    image.close();
                    throw failure;
                } finally { source.flush(); }
            } finally { reader.dispose(); }
        }
    }

    private void upload(NeteaseSkinLookup.Skin skin, NativeImage image, BooleanSupplier active, CompletableFuture<Texture> result) {
        DynamicTexture texture = null;
        Identifier id = Identifier.fromNamespaceAndPath("southside", "nel/skin/" + UUID.randomUUID());
        boolean installed = false;
        try {
            checkActive(active);
            texture = new DynamicTexture(() -> "NEL skin", image);
            Minecraft.getInstance().getTextureManager().register(id, texture);
            installed = true;
            registered.add(id);
            result.complete(new Texture(id, skin.mode() == 1 ? net.minecraft.world.entity.player.PlayerModelType.SLIM : net.minecraft.world.entity.player.PlayerModelType.WIDE));
        } catch (RuntimeException failure) {
            if (installed) {
                registered.remove(id);
                Minecraft.getInstance().getTextureManager().release(id);
            } else if (texture != null) texture.close();
            else image.close();
            result.completeExceptionally(failure);
        }
    }

    @Override public void close() {
        if (!closed.compareAndSet(false, true)) return;
        downloads.values().forEach(future -> future.completeExceptionally(new CancellationException("NEL skin session closed")));
        downloads.clear();
        Minecraft client = Minecraft.getInstance();
        client.execute(() -> {
            registered.forEach(client.getTextureManager()::release);
            registered.clear();
        });
    }
}
