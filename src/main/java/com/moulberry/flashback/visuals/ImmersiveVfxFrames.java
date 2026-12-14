package com.moulberry.flashback.visuals;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.visuals.RecordedEntityAnimation.Sample;
import com.moulberry.flashback.visuals.RecordedEntityAnimation.Track;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.io.*;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/** Records the native renderer's resolved quads and reuses its material and shader routing on replay. */
public final class ImmersiveVfxFrames {
    private static final String BEDROCK = "com.shinyflvres.immersivevfx.bedrock.";
    private static final int MAX_QUADS = 1800;
    private static final int MAX_BYTES = MAX_QUADS * 230 + 32;
    private static final float[] FALLBACK = {-1};
    private static final float[] EMPTY = {0};
    private static final ThreadLocal<Frame> capture = new ThreadLocal<>();
    private static @Nullable Bindings bindings;
    private static boolean unavailable;
    private static @Nullable Sample cachedSample;
    private static @Nullable Frame cachedFrame;

    private record Bindings(Field id, Field world, Method effect, Method draw, Class<?> sink) {}
    private record Quad(String id, float[] vertices, float[] material, int light, boolean weather, boolean floating) {}
    private record Frame(Vec3 origin, List<Quad> quads) {}

    private ImmersiveVfxFrames() {}

    public static void render(Object system, Object sink, Vec3 camera, Runnable draw) {
        if (!RecordedEnvironment.active() || unavailable) {
            draw.run();
            return;
        }
        var api = bindings();
        if (api == null || !api.sink.isInstance(sink)) {
            draw.run();
            return;
        }
        if (Flashback.isInReplay()) {
            if (!drawRecorded(api, system, sink, camera)) draw.run();
            return;
        }
        boolean captured = RecordedEnvironment.capture(Track.IMMERSIVE_VFX_QUADS, 0.48, () -> {
            var frame = new Frame(camera, new ArrayList<>());
            capture.set(frame);
            try {
                draw.run();
            } finally {
                capture.remove();
            }
            return encode(frame);
        });
        if (!captured) draw.run();
    }

    public static void quad(Object def, double x0, double y0, double z0, double x1, double y1, double z1,
                            double x2, double y2, double z2, double x3, double y3, double z3,
                            float u0, float u1, float v0, float v1, float a, float r, float g, float b,
                            int light, boolean weather, boolean floating) {
        Frame frame = capture.get();
        if (frame == null || frame.quads.size() > MAX_QUADS) return;
        try {
            String id = (String)bindings.id.get(def);
            float[] vertices = {(float)x0, (float)y0, (float)z0, (float)x1, (float)y1, (float)z1,
                (float)x2, (float)y2, (float)z2, (float)x3, (float)y3, (float)z3};
            frame.quads.add(new Quad(id, vertices, new float[]{u0, u1, v0, v1, a, r, g, b}, light, weather, floating));
        } catch (ReflectiveOperationException error) {
            unavailable = true;
            Flashback.LOGGER.warn("Could not identify an ImmersiveVFX particle", error);
        }
    }

    private static boolean drawRecorded(Bindings api, Object system, Object sink, Vec3 camera) {
        var sample = RecordedEnvironment.sample(Track.IMMERSIVE_VFX_QUADS, 2.0);
        if (sample == null) return false;
        if (cachedSample != sample) {
            cachedSample = sample;
            cachedFrame = decode(sample.values());
        }
        var frame = cachedFrame;
        if (frame == null) return false;
        if (frame.quads.isEmpty()) return true;
        var delta = frame.origin.subtract(camera);
        try {
            var world = api.world.get(system);
            var definitions = new HashMap<String, Object>();
            for (var quad : frame.quads) {
                if (definitions.containsKey(quad.id)) continue;
                var definition = api.effect.invoke(world, quad.id);
                if (definition == null) return false;
                definitions.put(quad.id, definition);
            }
            for (var quad : frame.quads) {
                var v = quad.vertices;
                var m = quad.material;
                api.draw.invoke(sink, definitions.get(quad.id),
                    v[0]+delta.x, v[1]+delta.y, v[2]+delta.z, v[3]+delta.x, v[4]+delta.y, v[5]+delta.z,
                    v[6]+delta.x, v[7]+delta.y, v[8]+delta.z, v[9]+delta.x, v[10]+delta.y, v[11]+delta.z,
                    m[0], m[1], m[2], m[3], m[4], m[5], m[6], m[7], quad.light, quad.weather, quad.floating);
            }
            return true;
        } catch (ReflectiveOperationException | LinkageError error) {
            unavailable = true;
            Flashback.LOGGER.warn("Could not submit recorded ImmersiveVFX particles", error);
            return false;
        }
    }

    private static @Nullable Bindings bindings() {
        if (bindings != null) return bindings;
        try {
            Class<?> def = Class.forName(BEDROCK + "ParticleDef");
            Class<?> system = Class.forName(BEDROCK + "ParticleSystem");
            Class<?> sink = Class.forName(BEDROCK + "ParticleSystem$QuadSink");
            Class<?> world = Class.forName(BEDROCK + "ParticleSystem$World");
            var worldField = system.getDeclaredField("world");
            worldField.setAccessible(true);
            var draw = sink.getMethod("quad", def, double.class, double.class, double.class, double.class,
                double.class, double.class, double.class, double.class, double.class, double.class, double.class,
                double.class, float.class, float.class, float.class, float.class, float.class, float.class,
                float.class, float.class, int.class, boolean.class, boolean.class);
            return bindings = new Bindings(def.getField("id"), worldField, world.getMethod("effect", String.class), draw, sink);
        } catch (ReflectiveOperationException | LinkageError error) {
            unavailable = true;
            Flashback.LOGGER.warn("ImmersiveVFX particle interface is unavailable", error);
            return null;
        }
    }

    private static float[] encode(Frame frame) {
        if (unavailable || frame.quads.size() > MAX_QUADS) return FALLBACK;
        if (frame.quads.isEmpty()) return EMPTY;
        try {
            var bytes = new ByteArrayOutputStream();
            var out = new DataOutputStream(bytes);
            out.writeDouble(frame.origin.x);
            out.writeDouble(frame.origin.y);
            out.writeDouble(frame.origin.z);
            out.writeShort(frame.quads.size());
            for (var quad : frame.quads) {
                out.writeUTF(quad.id);
                for (float value : quad.vertices) out.writeFloat(value);
                for (float value : quad.material) out.writeFloat(value);
                out.writeInt(quad.light);
                out.writeBoolean(quad.weather);
                out.writeBoolean(quad.floating);
            }
            var encoded = EnvironmentBytes.encode(bytes.toByteArray());
            return encoded == null ? FALLBACK : encoded;
        } catch (IOException error) {
            return FALLBACK;
        }
    }

    private static @Nullable Frame decode(float[] values) {
        if (values.length == 1) return values[0] == 0 ? new Frame(Vec3.ZERO, List.of()) : null;
        try {
            var in = new DataInputStream(new ByteArrayInputStream(EnvironmentBytes.decode(values, MAX_BYTES)));
            var origin = new Vec3(in.readDouble(), in.readDouble(), in.readDouble());
            int count = in.readUnsignedShort();
            if (!Double.isFinite(origin.x) || !Double.isFinite(origin.y) || !Double.isFinite(origin.z) || count > MAX_QUADS) return null;
            var result = new ArrayList<Quad>(count);
            for (int i = 0; i < count; i++) {
                var id = in.readUTF();
                var vertices = readFloats(in, 12);
                var material = readFloats(in, 8);
                result.add(new Quad(id, vertices, material, in.readInt(), in.readBoolean(), in.readBoolean()));
            }
            return in.available() == 0 ? new Frame(origin, result) : null;
        } catch (IOException error) {
            return null;
        }
    }

    private static float[] readFloats(DataInputStream in, int size) throws IOException {
        var result = new float[size];
        for (int i = 0; i < size; i++) {
            result[i] = in.readFloat();
            if (!Float.isFinite(result[i])) throw new IOException("Non-finite particle vertex");
        }
        return result;
    }
}
