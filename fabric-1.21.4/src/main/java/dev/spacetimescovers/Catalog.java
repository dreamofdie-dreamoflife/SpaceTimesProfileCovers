package dev.spacetimescovers;

import com.google.gson.Gson;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.AbstractTexture;
import com.mojang.blaze3d.platform.TextureUtil;
import net.minecraft.util.Identifier;

import javax.imageio.ImageIO;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.slf4j.LoggerFactory;
import java.util.zip.ZipInputStream;

public final class Catalog {
    static final int TEXTURE_WIDTH = 704;
    static final int TEXTURE_HEIGHT = 360;
    private static final String BASE = "https://raw.githubusercontent.com/dreamofdie-dreamoflife/SpaceTimesProfileCovers/main/";
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
    private static final ExecutorService DOWNLOADS = downloadPool(4);
    private static final ExecutorService PREFETCH = downloadPool(2);
    private static final ExecutorService DECODERS = downloadPool(2);
    private static final Map<String, CompletableFuture<NativeImage>> DECODED = new ConcurrentHashMap<>();
    private static final Map<String, Identifier> LAST_FRAME = new HashMap<>();
    private static final Map<String, CompletableFuture<byte[]>> IMAGES = new ConcurrentHashMap<>();
    private static final Map<String, CompletableFuture<Map<String, FrameData>>> ANIMATIONS = new ConcurrentHashMap<>();
    private static final Map<String, Identifier> TEXTURES = new HashMap<>();
    private static final Gson JSON = new Gson();
    static volatile List<Cover> covers = List.of();
    static volatile boolean loading;
    static volatile boolean failed;

    private Catalog() {}

    private record FrameData(byte[] color, byte[] alpha) {}

    private static ExecutorService downloadPool(int threads) {
        return Executors.newFixedThreadPool(threads, task -> {
            Thread thread = new Thread(task, "Profile Covers");
            thread.setDaemon(true);
            return thread;
        });
    }

    public record Cover(String id, List<String> frames, List<Integer> frameMillis) {
        public String frame(long millis) {
            if (frames.size() == 1) return frames.getFirst();
            int duration = 0;
            for (int delay : frameMillis) duration += delay;
            long position = Math.floorMod(millis, (long) duration);
            for (int i = 0; i < frames.size(); i++) {
                position -= frameMillis.get(i);
                if (position < 0) return frames.get(i);
            }
            return frames.getLast();
        }
    }

    static void refresh() {
        if (loading) return;
        loading = true;
        failed = false;
        CompletableFuture.supplyAsync(() -> {
            Cover[] entries = JSON.fromJson(new String(fetch("catalog.json", 250_000),
                    java.nio.charset.StandardCharsets.UTF_8), Cover[].class);
            return Arrays.stream(entries).filter(cover -> cover.id != null && cover.id.matches("[a-z0-9-]{1,64}") && cover.frames != null
                    && !cover.frames.isEmpty() && cover.frames.size() <= 128 && cover.frameMillis != null && cover.frameMillis.size() == cover.frames.size()
                    && cover.frameMillis.stream().allMatch(delay -> delay != null && delay >= 20 && delay <= 10000)
                    && cover.frames.stream().allMatch(name -> name.matches("[a-f0-9]{24}\\.png"))).toList();
        }, DOWNLOADS).whenComplete((entries, error) -> {
            if (error == null) {
                covers = entries;
                Cover selected = active();
                if (selected != null) preload(selected);
            } else {
                failed = true;
            }
            loading = false;
        });
    }

    public static Cover active() {
        for (Cover cover : covers) {
            if (cover.id.equals(ProfileCovers.selected)) return cover;
        }
        return null;
    }

    static void preload(Cover cover) {
        request(cover.frames.getFirst());
        if (cover.frames.size() > 1) animation(cover);
    }

    private static CompletableFuture<byte[]> request(String name) {
        return IMAGES.computeIfAbsent(name, key -> CompletableFuture
                .supplyAsync(() -> fetch("covers-restored/" + key, 1_000_000), DOWNLOADS));
    }

    private static CompletableFuture<Map<String, FrameData>> animation(Cover cover) {
        return ANIMATIONS.computeIfAbsent(cover.id, key -> {
            CompletableFuture<Map<String, FrameData>> pending = CompletableFuture
                    .supplyAsync(() -> readAnimation(cover), PREFETCH);
            pending.whenComplete((frames, error) -> {
                if (error != null) {
                    LoggerFactory.getLogger("ProfileCovers").warn("Could not load animation {}", key, error);
                    CompletableFuture.delayedExecutor(4, TimeUnit.SECONDS)
                            .execute(() -> ANIMATIONS.remove(key, pending));
                }
            });
            return pending;
        });
    }

    private static Map<String, FrameData> readAnimation(Cover cover) {
        byte[] zip = fetch("animations/" + cover.id + "-compact.zip", 16_000_000);
        Map<String, byte[]> entries = new HashMap<>();
        try (ZipInputStream input = new ZipInputStream(new ByteArrayInputStream(zip))) {
            for (var entry = input.getNextEntry(); entry != null; entry = input.getNextEntry()) {
                String name = entry.getName();
                int suffix = name.lastIndexOf('.');
                if (suffix < 0 || !cover.frames.contains(name.substring(0, suffix))
                        || !(name.endsWith(".jpg") || name.endsWith(".alpha")) || entries.containsKey(name)) {
                    throw new IOException("Unexpected animation frame: " + name);
                }
                byte[] data = input.readNBytes(1_000_001);
                if (data.length > 1_000_000) throw new IOException("Animation frame exceeds limit");
                entries.put(name, data);
            }
            Map<String, FrameData> frames = new HashMap<>();
            for (String name : cover.frames) {
                byte[] color = entries.get(name + ".jpg");
                byte[] alpha = entries.get(name + ".alpha");
                if (color == null || alpha == null) throw new IOException("Incomplete animation");
                frames.put(name, new FrameData(color, alpha));
            }
            return frames;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    static void retry() {
        DECODED.entrySet().removeIf(entry -> entry.getValue().isCompletedExceptionally());
        IMAGES.entrySet().removeIf(entry -> entry.getValue().isCompletedExceptionally());
        ANIMATIONS.entrySet().removeIf(entry -> entry.getValue().isCompletedExceptionally());
        refresh();
    }

    public static Identifier texture(Cover cover, long millis) {
        String first = cover.frames.getFirst();
        if (cover.frames.size() > 1) {
            var pending = animation(cover);
            if (pending.isDone() && !pending.isCompletedExceptionally()) {
                Map<String, FrameData> frames = pending.getNow(null);
                if (frames != null) {
                    String name = cover.frame(millis);
                    int next = (cover.frames.indexOf(name) + 1) % cover.frames.size();
                    FrameData frame = frames.get(name);
                    Identifier id = texture(name, frame.color, frame.alpha);
                    String upcoming = cover.frames.get(next);
                    FrameData nextFrame = frames.get(upcoming);
                    if (!TEXTURES.containsKey(upcoming)) decode(upcoming, nextFrame.color, nextFrame.alpha);
                    if (id != null) {
                        LAST_FRAME.put(cover.id, id);
                        return id;
                    }
                    Identifier previous = LAST_FRAME.get(cover.id);
                    if (previous != null) return previous;
                }
            }
        }
        var pending = request(first);
        return texture(first, pending.isDone() && !pending.isCompletedExceptionally() ? pending.getNow(null) : null, null);
    }

    private static CompletableFuture<NativeImage> decode(String name, byte[] data, byte[] mask) {
        return DECODED.computeIfAbsent(name, key -> CompletableFuture.supplyAsync(() -> {
            try {
                return mask == null ? NativeImage.read(data) : decodeFrame(data, mask);
            } catch (IOException e) {
                throw new IllegalStateException("Could not decode cover " + key, e);
            }
        }, DECODERS));
    }

    private static Identifier texture(String name, byte[] data, byte[] mask) {
        Identifier existing = TEXTURES.get(name);
        if (existing != null || data == null) return existing;
        var decoded = decode(name, data, mask);
        if (!decoded.isDone() || decoded.isCompletedExceptionally()) return null;
        try (NativeImage image = decoded.join()) {
            if (image.getWidth() != TEXTURE_WIDTH || image.getHeight() != TEXTURE_HEIGHT) {
                return null;
            }
            Identifier id = Identifier.of("spacetimescovers", "remote/" + name);
            var texture = new AbstractTexture() {};
            TextureUtil.prepareImage(texture.getGlId(), image.getWidth(), image.getHeight());
            image.upload(0, 0, 0, false);
            texture.setFilter(true, false);
            MinecraftClient.getInstance().getTextureManager().registerTexture(id, texture);
            TEXTURES.put(name, id);
            DECODED.remove(name, decoded);
            return id;
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    private static NativeImage decodeFrame(byte[] data, byte[] mask) throws IOException {
        var color = ImageIO.read(new ByteArrayInputStream(data));
        var alpha = ImageIO.read(new ByteArrayInputStream(mask));
        if (color == null || alpha == null || color.getWidth() != TEXTURE_WIDTH
                || color.getHeight() != TEXTURE_HEIGHT || alpha.getWidth() != TEXTURE_WIDTH
                || alpha.getHeight() != TEXTURE_HEIGHT) {
            throw new IOException("Invalid animation frame dimensions");
        }
        int[] pixels = color.getRGB(0, 0, TEXTURE_WIDTH, TEXTURE_HEIGHT, null, 0, TEXTURE_WIDTH);
        int[] opacity = alpha.getRaster().getSamples(0, 0, TEXTURE_WIDTH, TEXTURE_HEIGHT, 0, (int[]) null);
        NativeImage result = new NativeImage(TEXTURE_WIDTH, TEXTURE_HEIGHT, false);
        for (int y = 0; y < TEXTURE_HEIGHT; y++) {
            for (int x = 0; x < TEXTURE_WIDTH; x++) {
                int index = y * TEXTURE_WIDTH + x;
                result.setColorArgb(x, y, (pixels[index] & 0xffffff) | (opacity[index] << 24));
            }
        }
        return result;
    }

    private static byte[] fetch(String path, int limit) {
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(BASE + path))
                    .timeout(Duration.ofSeconds(25)).build();
            HttpResponse<java.io.InputStream> response = HTTP.send(request, HttpResponse.BodyHandlers.ofInputStream());
            try (var body = response.body()) {
                if (response.statusCode() != 200) throw new IOException("HTTP " + response.statusCode());
                byte[] bytes = body.readNBytes(limit + 1);
                if (bytes.length > limit) throw new IOException("Asset exceeds size limit");
                return bytes;
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
