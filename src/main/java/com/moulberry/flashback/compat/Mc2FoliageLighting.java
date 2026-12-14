package com.moulberry.flashback.compat;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.playback.ReplayServer;
import com.moulberry.flashback.record.Recorder;
import com.moulberry.flashback.visuals.EnvironmentBytes;
import com.moulberry.flashback.visuals.RecordedEntityAnimation.Track;
import com.moulberry.flashback.visuals.RecordedEnvironment;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.HashMap;
import java.util.Map;

/** Preserves MC2's baked light even when a replay seek changes the order in which chunks and light arrive. */
public final class Mc2FoliageLighting {
    private static final boolean INSTALLED = FabricLoader.getInstance().isModLoaded("mc2_interactivefoliage");
    // MC2 26.3 keeps the standard block vertex prefix in both its vanilla and Iris formats.
    private static final int LIGHT_OFFSET = 24;
    private static final int MIN_STRIDE = 36;
    private static final int MAX_VERTICES = 32768;
    private static final int HEADER_BYTES = Long.BYTES + Integer.BYTES;
    private static final int[] GEOMETRY_OFFSETS = {0, 4, 8, 16, 20};
    private static final long SECTION_SCOPE = 0x4d43324c49474854L;
    private static final int HEARTBEAT = 60;
    private static final Map<Long, Saved> saved = new HashMap<>();
    private static WeakReference<Recorder> recorderOwner = new WeakReference<>(null);
    private static WeakReference<ReplayServer> replayOwner = new WeakReference<>(null);
    private static int generation;
    private static long lastScan = Long.MIN_VALUE;
    private static Binding binding;
    private static boolean unavailable;

    private record Binding(Field regions, Field sections, Field key, Field origin, Field data, Field stride, Field count,
                           Method discardAll) {}
    private record Saved(Object section, long time, float[] encoded) {}
    private record Mesh(ByteBuffer data, int stride, int vertices) {}

    private Mc2FoliageLighting() {}

    public static void beforeFrame(Minecraft client) {
        if (!INSTALLED || unavailable || client.level == null || !RecordedEnvironment.active()) return;
        try {
            var access = bind();
            if (Flashback.RECORDER != null && !Flashback.isInReplay()) {
                captureExisting(client, access);
            } else {
                resetAfterSeek(access);
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            unavailable = true;
            Flashback.LOGGER.warn("MC2 foliage replay lighting is unavailable", error);
        }
    }

    private static void captureExisting(Minecraft client, Binding access) throws ReflectiveOperationException {
        var recorder = Flashback.RECORDER;
        if (recorderOwner.get() != recorder) {
            recorderOwner = new WeakReference<>(recorder);
            saved.clear();
            lastScan = Long.MIN_VALUE;
        }
        if (client.level == null || !client.gameRenderer.mainCamera().isInitialized()) return;
        long now = client.level.getGameTime();
        if (now == lastScan) return;
        lastScan = now;
        var camera = client.gameRenderer.mainCamera().position();
        boolean captured = false;
        for (var region : ((Map<?, ?>)access.regions.get(null)).values()) {
            for (Object section : (Object[])access.sections.get(region)) {
                if (section == null) continue;
                var origin = (BlockPos)access.origin.get(section);
                if (camera.distanceToSqr(origin.getX() + 8, origin.getY() + 8, origin.getZ() + 8) > 72 * 72) continue;
                long key = access.key.getLong(section);
                RecordedEnvironment.capture(Track.MC2_FOLIAGE_LIGHT, SECTION_SCOPE, key, 1.4,
                    () -> captureSection(access, section, key, now));
                captured = true;
            }
        }
        if (captured) RecordedEnvironment.capture(Track.MC2_FOLIAGE_LIGHT, 8.0, () -> new float[0]);
        if (saved.size() > 256) saved.values().removeIf(entry -> now - entry.time > HEARTBEAT);
    }

    private static float @Nullable [] captureSection(Binding access, Object section, long key, long time) {
        var old = saved.get(key);
        if (old != null && old.section == section) {
            if (time - old.time < HEARTBEAT) return null;
            saved.put(key, new Saved(section, time, old.encoded));
            return old.encoded;
        }
        try {
            var mesh = mesh(access, section);
            if (mesh == null) return null;
            var raw = ByteBuffer.allocate(HEADER_BYTES + mesh.vertices * Integer.BYTES);
            raw.putLong(geometryHash(mesh)).putInt(mesh.vertices);
            for (int vertex = 0; vertex < mesh.vertices; vertex++) {
                raw.putInt(mesh.data.getInt(vertex * mesh.stride + LIGHT_OFFSET));
            }
            var encoded = EnvironmentBytes.encode(raw.array());
            if (encoded != null) {
                if (old != null && time - old.time < HEARTBEAT && java.util.Arrays.equals(old.encoded, encoded)) {
                    saved.put(key, new Saved(section, old.time, old.encoded));
                    return null;
                }
                saved.put(key, new Saved(section, time, encoded));
            }
            return encoded;
        } catch (ReflectiveOperationException | IOException error) {
            throw new IllegalStateException("Could not read MC2's baked light", error);
        }
    }

    private static void resetAfterSeek(Binding access) throws ReflectiveOperationException {
        var replay = Flashback.getReplayServer();
        if (replay == null || !replay.doClientRendering() || RecordedEnvironment.sample(Track.MC2_FOLIAGE_LIGHT, 16.0) == null) return;
        int current = replay.getSeekGeneration();
        if (replayOwner.get() == replay && generation == current) return;
        replayOwner = new WeakReference<>(replay);
        generation = current;
        access.discardAll.invoke(null);
    }

    public static void restoreSection(long key, Object section) {
        if (unavailable || section == null || !Flashback.isInReplay()) return;
        var snapshot = RecordedEnvironment.sample(Track.MC2_FOLIAGE_LIGHT, SECTION_SCOPE, key, HEARTBEAT + 12);
        if (snapshot == null) return;
        try {
            var mesh = mesh(bind(), section);
            if (mesh == null) return;
            int expected = HEADER_BYTES + mesh.vertices * Integer.BYTES;
            byte[] bytes = EnvironmentBytes.decode(snapshot.values(), HEADER_BYTES + MAX_VERTICES * Integer.BYTES);
            if (bytes.length != expected) return;
            var raw = ByteBuffer.wrap(bytes);
            if (raw.getLong() != geometryHash(mesh) || raw.getInt() != mesh.vertices) return;
            for (int vertex = 0; vertex < mesh.vertices; vertex++) {
                mesh.data.putInt(vertex * mesh.stride + LIGHT_OFFSET, raw.getInt());
            }
        } catch (ReflectiveOperationException | IOException | RuntimeException error) {
            Flashback.LOGGER.debug("Could not apply the recorded light for MC2 section {}", key, error);
        }
    }

    private static @Nullable Mesh mesh(Binding access, Object section) throws IllegalAccessException {
        var buffer = ((ByteBuffer)access.data.get(section)).duplicate().order(ByteOrder.LITTLE_ENDIAN);
        int stride = access.stride.getInt(section);
        int vertices = access.count.getInt(section);
        if (stride < MIN_STRIDE || vertices < 1 || vertices > MAX_VERTICES || (long)stride * vertices > buffer.limit()) return null;
        return new Mesh(buffer, stride, vertices);
    }

    private static long geometryHash(Mesh mesh) {
        long hash = 0xcbf29ce484222325L;
        for (int vertex = 0; vertex < mesh.vertices; vertex++) {
            int base = vertex * mesh.stride;
            // Position and the base texture coordinates identify the same vertex in either shader layout.
            for (int offset : GEOMETRY_OFFSETS) {
                hash = (hash ^ Integer.toUnsignedLong(mesh.data.getInt(base + offset))) * 0x100000001b3L;
            }
        }
        return hash;
    }

    private static Binding bind() throws ReflectiveOperationException {
        if (binding != null) return binding;
        var type = Class.forName("net.karto.mc2.mc2_interactivefoliage.gpu.GpuFoliageRenderer");
        var region = Class.forName(type.getName() + "$Region");
        var section = Class.forName(type.getName() + "$Section");
        return binding = new Binding(field(type, "REGIONS"), field(region, "sections"), field(section, "key"), field(section, "origin"),
            field(section, "data"), field(section, "stride"), field(section, "vertexCount"), type.getMethod("discardAll"));
    }

    private static Field field(Class<?> owner, String name) throws NoSuchFieldException {
        var field = owner.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }
}
