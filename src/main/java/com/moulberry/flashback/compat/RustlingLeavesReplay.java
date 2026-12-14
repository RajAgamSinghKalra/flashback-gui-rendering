package com.moulberry.flashback.compat;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.visuals.EnvironmentBytes;
import com.moulberry.flashback.visuals.CameraStateHandler;
import com.moulberry.flashback.visuals.RecordedEntityAnimation.Sample;
import com.moulberry.flashback.visuals.RecordedEntityAnimation.Track;
import com.moulberry.flashback.visuals.RecordedEnvironment;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.io.*;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.ref.WeakReference;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

/** Supplies recorded data only during the mod's native render call. Live litter storage stays untouched. */
public final class RustlingLeavesReplay {
    private static final int MAX_LEAVES = 512;
    private static final int CHUNK_RADIUS = 1;
    private static final int MAX_CHUNK_BYTES = 180_000;
    private static final int LITTER_HEARTBEAT = 60;
    private static final long CHUNK_SCOPE = 0x4c49545445524348L;
    private static Binding binding;
    private static boolean unavailable;

    private record Binding(Field pool, Field field, Constructor<?> newPool, Field highWater, Field[] leafArrays,
                           Method highWaterRead, Constructor<?> newField, Field fieldSettings, Field fieldTerrain,
                           Method findChunk, Method chunks, Method putChunk, Method clearField, Method writeChunk,
                           Method readChunk, Field[] chunkArrays, Method total, Method setTotal, Field chunkX, Field chunkZ,
                           Method revision) {}

    private record ChunkSample(Sample sample, Object chunk) {}
    private record CapturedChunk(Object chunk, int revision, long sentAt, float[] data) {}

    public static final class RenderState {
        private final Map<Long, ChunkSample> chunks = new HashMap<>();
        private final Map<Long, CapturedChunk> captureChunks = new HashMap<>();
        private WeakReference<Object> recorder = new WeakReference<>(null);
        private Sample leaves;
        private Object replayPool;
        private Object replayField;
    }

    public record Restore(Field poolField, Field litterField, Object renderer, Object pool, Object litter, float partialTick) {
        public void restore() {
            try {
                poolField.set(renderer, pool);
                litterField.set(renderer, litter);
            } catch (IllegalAccessException error) {
                throw new IllegalStateException("Could not return Rustling Leaves to its live render state", error);
            }
        }
    }

    private RustlingLeavesReplay() {}

    public static @Nullable Restore prepare(Object renderer, RenderState state, Vec3 camera) {
        if (!RecordedEnvironment.active() || unavailable) return null;
        try {
            Binding access = bind(renderer.getClass());
            Object nativePool = access.pool.get(renderer);
            Object nativeField = access.field.get(renderer);
            if (!Flashback.isInReplay()) {
                RecordedEnvironment.capture(Track.RUSTLING_LEAVES, 0.85, () -> captureLeaves(access, nativePool));
                captureLitter(access, state, nativeField, camera);
                return null;
            }

            var sample = RecordedEnvironment.sample(Track.RUSTLING_LEAVES, 3);
            if (sample == null) return null;
            if (state.replayPool == null) state.replayPool = access.newPool.newInstance(MAX_LEAVES);
            if (sample != state.leaves) {
                readLeaves(access, state.replayPool, sample.values());
                state.leaves = sample;
            }

            Object litter = restoreLitter(access, state, nativeField);
            // Pool entries contain the native endpoints for their sampled client tick.
            double time = CameraStateHandler.currentReplaySampleTime(0);
            float partial = (float)Mth.clamp(time - Math.floor(sample.time()), 0, 1);
            var restore = new Restore(access.pool, access.field, renderer, nativePool, nativeField, partial);
            try {
                access.pool.set(renderer, state.replayPool);
                access.field.set(renderer, litter);
            } catch (ReflectiveOperationException error) {
                restore.restore();
                throw error;
            }
            return restore;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            unavailable = true;
            Flashback.LOGGER.warn("Rustling Leaves replay state unavailable", error);
            return null;
        } catch (IOException error) {
            Flashback.LOGGER.debug("Could not decode recorded Rustling Leaves state", error);
            return null;
        }
    }

    private static float @Nullable [] captureLeaves(Binding access, Object pool) {
        try {
            Object[] arrays = arrays(access.leafArrays, pool);
            byte[] states = (byte[])arrays[0];
            int highWater = (int)access.highWaterRead.invoke(pool);
            var bytes = new ByteArrayOutputStream();
            try (var data = new DataOutputStream(bytes)) {
                int written = 0;
                for (int i = 0; i < highWater && written < MAX_LEAVES; i++) {
                    if (states[i] == 0) continue;
                    for (Object array : arrays) writeComponent(data, array, i);
                    written++;
                }
            }
            return EnvironmentBytes.encode(bytes.toByteArray());
        } catch (ReflectiveOperationException | IOException error) {
            throw new IllegalStateException("Could not capture moving leaves", error);
        }
    }

    private static void readLeaves(Binding access, Object pool, float[] encoded) throws ReflectiveOperationException, IOException {
        var bytes = EnvironmentBytes.decode(encoded, MAX_LEAVES * 128);
        var data = new DataInputStream(new ByteArrayInputStream(bytes));
        Object[] arrays = arrays(access.leafArrays, pool);
        int count = 0;
        while (data.available() > 0 && count < MAX_LEAVES) {
            for (Object array : arrays) readComponent(data, array, count);
            count++;
        }
        if (data.available() != 0) throw new IOException("Moving leaf snapshot exceeds its native pool");
        access.highWater.setInt(pool, count);
    }

    private static void captureLitter(Binding access, RenderState state, Object field, Vec3 camera) {
        var client = Minecraft.getInstance();
        if (client.level == null) return;
        long now = client.level.getGameTime();
        var recorder = Flashback.RECORDER;
        if (state.recorder.get() != recorder) {
            state.captureChunks.clear();
            state.recorder = new WeakReference<>(recorder);
        }
        int cx = Mth.floor(camera.x) >> 4;
        int cz = Mth.floor(camera.z) >> 4;
        RecordedEnvironment.capture(Track.RUSTLING_LITTER, 4.0, () -> {
            forgetDistant(state.captureChunks, cx, cz);
            return new float[]{cx, cz};
        });
        for (int z = cz - CHUNK_RADIUS; z <= cz + CHUNK_RADIUS; z++) {
            for (int x = cx - CHUNK_RADIUS; x <= cx + CHUNK_RADIUS; x++) {
                int chunkX = x;
                int chunkZ = z;
                long key = chunkKey(x, z);
                RecordedEnvironment.capture(Track.RUSTLING_LITTER, CHUNK_SCOPE, key, 4.0,
                    () -> captureChunk(access, field, state.captureChunks, key, chunkX, chunkZ, now));
            }
        }
    }

    private static float @Nullable [] captureChunk(Binding access, Object field, Map<Long, CapturedChunk> cache,
                                                   long key, int x, int z, long now) {
        try {
            Object chunk = access.findChunk.invoke(field, x, z);
            int revision = chunk == null ? 0 : (int)access.revision.invoke(chunk);
            var previous = cache.get(key);
            boolean heartbeat = previous == null || now - previous.sentAt >= LITTER_HEARTBEAT;
            if (previous != null && previous.chunk == chunk && previous.revision == revision) {
                if (heartbeat) cache.put(key, new CapturedChunk(chunk, revision, now, previous.data));
                return heartbeat ? previous.data : null;
            }
            var encoded = encodeChunk(access, chunk);
            if (encoded == null) return null;
            if (!heartbeat && Arrays.equals(previous.data, encoded)) {
                cache.put(key, new CapturedChunk(chunk, revision, previous.sentAt, previous.data));
                return null;
            }
            cache.put(key, new CapturedChunk(chunk, revision, now, encoded));
            return encoded;
        } catch (ReflectiveOperationException | IOException error) {
            throw new IllegalStateException("Could not capture settled leaves", error);
        }
    }

    private static float @Nullable [] encodeChunk(Binding access, @Nullable Object chunk) throws ReflectiveOperationException, IOException {
        if (chunk == null || (int)access.total.invoke(chunk) == 0) return new float[0];
        var bytes = new ByteArrayOutputStream();
        try (var data = new DataOutputStream(bytes)) {
            access.writeChunk.invoke(chunk, data);
            Object[] arrays = arrays(access.chunkArrays, chunk);
            short[] pinned = (short[])arrays[0];
            for (int i = 0; i < pinned.length; i++) {
                if (pinned[i] == 0) continue;
                data.writeShort(i);
                for (int col = 0; col < arrays.length - 1; col++) writeComponent(data, arrays[col], i);
            }
        }
        return EnvironmentBytes.encode(bytes.toByteArray());
    }

    private static Object restoreLitter(Binding access, RenderState state, Object nativeField) throws ReflectiveOperationException, IOException {
        var manifest = RecordedEnvironment.sample(Track.RUSTLING_LITTER, 7.0);
        if (manifest == null || manifest.values().length != 2) return nativeField;
        if (state.replayField == null) {
            state.replayField = access.newField.newInstance(access.fieldSettings.get(nativeField), access.fieldTerrain.get(nativeField));
        }
        access.clearField.invoke(state.replayField);
        int cx = (int)manifest.values()[0];
        int cz = (int)manifest.values()[1];
        forgetDistant(state.chunks, cx, cz);
        for (Object chunk : (Collection<?>)access.chunks.invoke(nativeField)) {
            if (Math.abs(access.chunkX.getInt(chunk) - cx) > CHUNK_RADIUS || Math.abs(access.chunkZ.getInt(chunk) - cz) > CHUNK_RADIUS) {
                access.putChunk.invoke(state.replayField, chunk);
            }
        }
        for (int z = cz - CHUNK_RADIUS; z <= cz + CHUNK_RADIUS; z++) {
            for (int x = cx - CHUNK_RADIUS; x <= cx + CHUNK_RADIUS; x++) {
                long key = chunkKey(x, z);
                var sample = RecordedEnvironment.sample(Track.RUSTLING_LITTER, CHUNK_SCOPE, key, LITTER_HEARTBEAT + 8);
                if (sample == null) {
                    Object nativeChunk = access.findChunk.invoke(nativeField, x, z);
                    if (nativeChunk != null) access.putChunk.invoke(state.replayField, nativeChunk);
                    continue;
                }
                if (sample.values().length == 0) continue;
                var previous = state.chunks.get(key);
                Object chunk;
                if (previous != null && (previous.sample == sample || Arrays.equals(previous.sample.values(), sample.values()))) {
                    chunk = previous.chunk;
                    if (previous.sample != sample) state.chunks.put(key, new ChunkSample(sample, chunk));
                } else {
                    chunk = readChunk(access, sample.values());
                    state.chunks.put(key, new ChunkSample(sample, chunk));
                }
                access.putChunk.invoke(state.replayField, chunk);
            }
        }
        return state.replayField;
    }

    private static Object readChunk(Binding access, float[] encoded) throws ReflectiveOperationException, IOException {
        var data = new DataInputStream(new ByteArrayInputStream(EnvironmentBytes.decode(encoded, MAX_CHUNK_BYTES)));
        Object chunk = access.readChunk.invoke(null, data);
        Object[] arrays = arrays(access.chunkArrays, chunk);
        short[] pinned = (short[])arrays[0];
        short[] count = (short[])arrays[arrays.length - 1];
        int total = (int)access.total.invoke(chunk);
        while (data.available() > 0) {
            int cell = data.readUnsignedShort();
            if (cell >= count.length || pinned[cell] != 0) throw new IOException("Invalid pinned litter cell");
            for (int col = 0; col < arrays.length - 1; col++) readComponent(data, arrays[col], cell);
            if (pinned[cell] <= 0 || pinned[cell] > 360) throw new IOException("Invalid pinned litter count");
            count[cell] += pinned[cell];
            total += pinned[cell];
        }
        access.setTotal.invoke(chunk, total);
        return chunk;
    }

    private static Object[] arrays(Field[] fields, Object owner) throws IllegalAccessException {
        var arrays = new Object[fields.length];
        for (int i = 0; i < fields.length; i++) arrays[i] = fields[i].get(owner);
        return arrays;
    }

    private static void writeComponent(DataOutputStream data, Object array, int index) throws IOException {
        switch (array) {
            case double[] values -> data.writeDouble(values[index]);
            case float[] values -> data.writeFloat(values[index]);
            case int[] values -> data.writeInt(values[index]);
            case long[] values -> data.writeLong(values[index]);
            case short[] values -> data.writeShort(values[index]);
            case byte[] values -> data.writeByte(values[index]);
            case boolean[] values -> data.writeBoolean(values[index]);
            default -> throw new IOException("Unknown native foliage component");
        }
    }

    private static void readComponent(DataInputStream data, Object array, int index) throws IOException {
        switch (array) {
            case double[] values -> values[index] = data.readDouble();
            case float[] values -> values[index] = data.readFloat();
            case int[] values -> values[index] = data.readInt();
            case long[] values -> values[index] = data.readLong();
            case short[] values -> values[index] = data.readShort();
            case byte[] values -> values[index] = data.readByte();
            case boolean[] values -> values[index] = data.readBoolean();
            default -> throw new IOException("Unknown native foliage component");
        }
    }

    private static long chunkKey(int x, int z) {
        return (long)x << 32 | Integer.toUnsignedLong(z);
    }

    private static void forgetDistant(Map<Long, ?> cache, int x, int z) {
        cache.keySet().removeIf(key -> Math.abs((int)(key >> 32) - x) > CHUNK_RADIUS || Math.abs((int)(long)key - z) > CHUNK_RADIUS);
    }

    private static Field field(Class<?> owner, String name) throws NoSuchFieldException {
        var field = owner.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private static Field[] fields(Class<?> owner, String... names) throws NoSuchFieldException {
        var result = new Field[names.length];
        for (int i = 0; i < names.length; i++) result[i] = field(owner, names[i]);
        return result;
    }

    private static Binding bind(Class<?> renderer) throws ReflectiveOperationException {
        if (binding != null) return binding;
        Field poolField = field(renderer, "pool");
        Field litterField = field(renderer, "field");
        Class<?> pool = poolField.getType();
        Class<?> litter = litterField.getType();
        var findChunk = litter.getMethod("chunk", int.class, int.class);
        var chunk = findChunk.getReturnType();
        var settings = field(litter, "settings");
        var terrain = field(litter, "terrain");
        var newField = litter.getDeclaredConstructor(settings.getType(), terrain.getType());
        newField.setAccessible(true);
        var arrays = fields(pool, "state", "x", "y", "z", "prevX", "prevY", "prevZ", "yaw", "pitch", "roll", "prevYaw",
            "prevPitch", "prevRoll", "size", "lift", "prevLift", "color", "light", "shadow", "shadowSunlit", "age", "life",
            "sprite", "shape", "flags");
        var cells = fields(chunk, "pinned", "base", "color", "shape", "top", "topColor", "count");
        return binding = new Binding(poolField, litterField, pool.getConstructor(int.class), field(pool, "highWater"), arrays,
            pool.getMethod("highWater"), newField, settings, terrain, findChunk, litter.getMethod("chunks"),
            litter.getMethod("put", chunk), litter.getMethod("clear"),
            chunk.getMethod("write", DataOutput.class), chunk.getMethod("read", DataInput.class), cells, chunk.getMethod("total"),
            chunk.getMethod("setTotal", int.class), field(chunk, "x"), field(chunk, "z"), chunk.getMethod("revision"));
    }
}
