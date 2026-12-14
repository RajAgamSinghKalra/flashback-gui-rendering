package com.moulberry.flashback.visuals;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.visuals.RecordedEntityAnimation.Sample;
import com.moulberry.flashback.visuals.RecordedEntityAnimation.Track;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.function.IntPredicate;

/** Restores the native block-atlas precipitation strips while leaving fog, dust, and wipe logic in place. */
public final class RecordedGlassFilms {
    private static final String PACKAGE = "com.duffopuffo.weatherglass.client.";
    private static final int LIMIT = (RecordedEntityAnimation.AMBIENT_QUAD_VALUES - 1) * 3;
    private static final int MAX_STRIPS = 64;
    private static final int MAX_WIDTH = 128;
    private static final Channel[] CHANNELS = {
        new Channel(Track.GLASS_RAIN_FILM, "RAIN", "surface", 0),
        new Channel(Track.GLASS_TOP_FILM, "RAIN_TOP", "topSurface", 0),
        new Channel(Track.GLASS_SNOW_FILM, "SNOW", "snowSurface", 1)
    };
    private static final @Nullable Bindings bindings = bind();
    private static boolean failed;
    private static boolean renderingRecorded;

    private record Frame(int width, boolean shown, byte[][] strips) {}
    private record Bindings(Method atlas, Method atlasToken, Method show, Method resolution, Method upload, Field shown,
                            Field rainPixels, Field snowPixels, Class<?> pixelsType) {}

    private static final class Channel {
        final Track track;
        final String fieldName;
        final String surfaceName;
        final int showIndex;
        Identifier[][] sprites;
        Method getSurface, width, pixels;
        @Nullable Sample sample;
        @Nullable Frame frame;
        @Nullable Frame uploaded;
        @Nullable Object atlasToken;
        int uploadedWidth;

        Channel(Track track, String fieldName, String surfaceName, int showIndex) {
            this.track = track;
            this.fieldName = fieldName;
            this.surfaceName = surfaceName;
            this.showIndex = showIndex;
        }
    }

    private RecordedGlassFilms() {}

    public static void tick(Minecraft client, Runnable nativeTick) {
        if (bindings == null || failed || client.level == null || !RecordedEnvironment.active()) {
            nativeTick.run();
            for (var channel : CHANNELS) {
                channel.uploaded = null;
                channel.atlasToken = null;
            }
            return;
        }
        if (!Flashback.isInReplay()) {
            nativeTick.run();
            for (var channel : CHANNELS) RecordedEnvironment.capture(channel.track, 0.90, () -> capture(channel));
            return;
        }
        for (var channel : CHANNELS) {
            var sample = RecordedEnvironment.sample(channel.track, 3);
            if (sample != channel.sample) {
                channel.sample = sample;
                channel.frame = sample == null ? null : decode(sample.values());
            }
        }
        resumeNativeUploads();
        renderingRecorded = true;
        try {
            nativeTick.run();
        } finally {
            renderingRecorded = false;
        }
        apply(client);
    }

    private static void resumeNativeUploads() {
        try {
            for (var channel : CHANNELS) {
                if (channel.frame == null && channel.uploaded != null) {
                    (channel.showIndex == 0 ? bindings.rainPixels : bindings.snowPixels).setInt(null, -1);
                    channel.uploaded = null;
                }
            }
        } catch (IllegalAccessException error) {
            disable(error);
        }
    }

    public static boolean replaces(Identifier[] sprites) {
        if (!renderingRecorded) return false;
        for (var channel : CHANNELS) {
            if (channel.frame != null) {
                for (var row : channel.sprites) if (row == sprites) return true;
            }
        }
        return false;
    }

    public static boolean visibility(int index, boolean nativeVisibility) {
        if (!renderingRecorded) return nativeVisibility;
        for (var channel : CHANNELS) {
            if (channel.showIndex == index && channel.frame != null) return channel.frame.shown;
        }
        return nativeVisibility;
    }

    private static float @Nullable [] capture(Channel channel) {
        try {
            boolean shown = ((boolean[])bindings.shown.get(null))[channel.showIndex];
            if (!shown) return new float[]{0};
            Object surface = channel.getSurface.invoke(null);
            int width = (int)channel.width.invoke(surface);
            int index = (int)bindings.resolution.invoke(null, width);
            int count = channel.sprites[index].length / 4;
            int size = width * width * 16;
            if (width < 1 || width > MAX_WIDTH || count > MAX_STRIPS) return null;
            var bytes = new ByteArrayOutputStream();
            var out = new DataOutputStream(bytes);
            out.writeShort(width);
            out.writeShort(count);
            for (int i = 0; i < count; i++) {
                byte[] pixels = (byte[])channel.pixels.invoke(surface, i);
                if (pixels.length < size) return null;
                out.write(pixels, 0, size);
            }
            var values = EnvironmentBytes.encode(bytes.toByteArray(), LIMIT);
            return values == null ? new float[]{-1} : values;
        } catch (ReflectiveOperationException | IOException error) {
            disable(error);
            return null;
        }
    }

    private static @Nullable Frame decode(float[] values) {
        if (values.length == 1) return values[0] == 0 ? new Frame(0, false, new byte[0][]) : null;
        try {
            var in = new DataInputStream(new ByteArrayInputStream(EnvironmentBytes.decode(values,
                4 + MAX_WIDTH * MAX_WIDTH * MAX_STRIPS * 16, LIMIT)));
            int width = in.readUnsignedShort(), count = in.readUnsignedShort();
            if (width < 1 || width > MAX_WIDTH || count > MAX_STRIPS) return null;
            int size = width * width * 16;
            if (in.available() != size * count) return null;
            var strips = new byte[count][];
            for (int i = 0; i < count; i++) strips[i] = in.readNBytes(size);
            return new Frame(width, true, strips);
        } catch (IOException error) {
            return null;
        }
    }

    private static void apply(Minecraft client) {
        try {
            var atlas = (TextureAtlas)bindings.atlas.invoke(null, client);
            if (atlas == null) return;
            Object token = bindings.atlasToken.invoke(null, atlas);
            for (var channel : CHANNELS) {
                Frame frame = channel.frame;
                if (frame == null) {
                    channel.uploaded = null;
                    continue;
                }
                bindings.show.invoke(null, client, channel.showIndex, frame.shown);
                if (!frame.shown) continue;
                var surface = channel.getSurface.invoke(null);
                int width = (int)channel.width.invoke(surface);
                if (channel.uploaded == frame && channel.atlasToken == token && channel.uploadedWidth == width) continue;
                int index = (int)bindings.resolution.invoke(null, width);
                var sprites = channel.sprites[index];
                if (sprites.length != frame.strips.length * 4) continue;
                Frame previous = channel.atlasToken == token && channel.uploadedWidth == width ? channel.uploaded : null;
                var pixels = Proxy.newProxyInstance(bindings.pixelsType.getClassLoader(), new Class<?>[]{bindings.pixelsType},
                    (self, method, args) -> resized(frame.strips[(int)args[0]], frame.width, width));
                IntPredicate changed = i -> previous == null || previous.width != frame.width
                    || previous.strips.length != frame.strips.length || !Arrays.equals(previous.strips[i], frame.strips[i]);
                bindings.upload.invoke(null, atlas, sprites, width, pixels, changed, true);
                channel.uploaded = frame;
                channel.atlasToken = token;
                channel.uploadedWidth = width;
            }
        } catch (ReflectiveOperationException | IllegalArgumentException error) {
            disable(error);
        }
    }

    private static byte[] resized(byte[] pixels, int size, int target) {
        if (size == target) return pixels;
        byte[] result = new byte[target * target * 16];
        for (int side = 0; side < 4; side++) {
            for (int y = 0; y < target; y++) {
                for (int x = 0; x < target; x++) {
                    int out = ((side * target + y) * target + x) * 4;
                    int in = ((side * size + y * size / target) * size + x * size / target) * 4;
                    System.arraycopy(pixels, in, result, out, 4);
                }
            }
        }
        return result;
    }

    private static @Nullable Bindings bind() {
        if (!FabricLoader.getInstance().isModLoaded("weatherglass")) return null;
        try {
            var owner = Class.forName(PACKAGE + "FilmSprites");
            var uploader = Class.forName(PACKAGE + "SpriteUpload");
            var pixels = Class.forName(PACKAGE + "FilmSprites$Pixels");
            var show = owner.getDeclaredMethod("show", Minecraft.class, int.class, boolean.class);
            var upload = owner.getDeclaredMethod("uploadStrips", TextureAtlas.class, Identifier[].class, int.class,
                pixels, IntPredicate.class, boolean.class);
            Field shown = owner.getDeclaredField("SHOWN");
            Field rainPixels = owner.getDeclaredField("lastRainPixels");
            Field snowPixels = owner.getDeclaredField("lastSnowPixels");
            show.setAccessible(true);
            upload.setAccessible(true);
            shown.setAccessible(true);
            rainPixels.setAccessible(true);
            snowPixels.setAccessible(true);
            for (var channel : CHANNELS) {
                var field = owner.getDeclaredField(channel.fieldName);
                field.setAccessible(true);
                channel.sprites = (Identifier[][])field.get(null);
                channel.getSurface = owner.getMethod(channel.surfaceName);
                channel.width = channel.getSurface.getReturnType().getMethod("width");
                channel.pixels = channel.getSurface.getReturnType().getMethod("pixels", int.class);
            }
            return new Bindings(uploader.getMethod("atlas", Minecraft.class), uploader.getMethod("atlasToken", TextureAtlas.class),
                show, owner.getMethod("res", int.class), upload, shown, rainPixels, snowPixels, pixels);
        } catch (ReflectiveOperationException | LinkageError error) {
            disable(error);
            return null;
        }
    }

    private static void disable(Throwable error) {
        failed = true;
        Flashback.LOGGER.warn("Could not use recorded Weather Glass precipitation films", error);
    }
}
