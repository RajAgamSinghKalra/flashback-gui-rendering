package com.moulberry.flashback.visuals;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.visuals.RecordedEntityAnimation.Sample;
import com.moulberry.flashback.visuals.RecordedEntityAnimation.Track;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SingleQuadParticle.Layer;
import net.minecraft.client.renderer.state.level.ParticlesRenderState;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.io.*;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;

/** Captures resolved quads for particles that are constructed directly or react to live client state. */
public final class AmbientParticleFrames {
    private static final int MAX_QUADS = 6000;
    private static final int MAX_BYTES = MAX_QUADS * 192 + 32;
    private static final int MAX_COMPRESSED_BYTES = (RecordedEntityAnimation.AMBIENT_QUAD_VALUES - 1) * 3;
    private static final int COMPACT = 1 << 15;
    private static final int QUAD_BYTES = 59;
    private static final float[] EMPTY = {0};
    private static final float[] OVERFLOW = {-1};
    private static final Layer[] LAYERS = {Layer.OPAQUE, Layer.TRANSLUCENT, Layer.OPAQUE_TERRAIN,
        Layer.TRANSLUCENT_TERRAIN, Layer.OPAQUE_ITEMS, Layer.TRANSLUCENT_ITEMS};
    private static final String SOFT = "org.orecruncher.dsurround.effects.particles.SoftParticles";
    private static final String BLENDED = "pigcart.particlerain.particle.render.BlendedParticleRenderType";
    private static final ThreadLocal<Frame> active = new ThreadLocal<>();
    private static final EnumMap<Source, Cached> cache = new EnumMap<>(Source.class);

    private enum Source {
        SURROUNDINGS("dsurround", "org.orecruncher.dsurround.", Track.SURROUNDINGS_PARTICLES),
        RAIN("particlerain", "pigcart.particlerain.", Track.PARTICLE_RAIN_QUADS),
        SUBTLE("subtle_effects", "einstein.subtle_effects.", Track.SUBTLE_PARTICLES),
        WILDLIFE("worldalive", "pigcart.cosycritters.", Track.WORLD_ALIVE_PARTICLES),
        RIPPLE("ripple", "", Track.RIPPLE_PARTICLES);

        final boolean loaded;
        final String prefix;
        final Track track;

        Source(String id, String prefix, Track track) {
            this.loaded = FabricLoader.getInstance().isModLoaded(id);
            this.prefix = prefix;
            this.track = track;
        }
    }

    private static final Source[] SOURCES = Source.values();
    private static final ClassValue<Owner> OWNER = new ClassValue<>() {
        @Override
        protected Owner computeValue(Class<?> type) {
            for (Source source : SOURCES) {
                if (source != Source.RIPPLE && source.loaded && type.getName().startsWith(source.prefix)) {
                    return new Owner(source, false);
                }
            }
            return new Owner(null, Source.RIPPLE.loaded && Particle.class.isAssignableFrom(type));
        }
    };
    private record Owner(@Nullable Source source, boolean classifyRipple) {}
    private static Method rippleClassify;
    private static boolean rippleUnavailable;

    private record ModLayer(String owner, String field, @Nullable String fallback, @Nullable String selector) {
        @Nullable Layer find(String name) throws ReflectiveOperationException {
            return name == null ? null : (Layer)Class.forName(owner).getField(name).get(null);
        }
    }
    private static final ModLayer[] MOD_LAYERS = {
        new ModLayer(BLENDED, "INSTANCE", null, null),
        new ModLayer(SOFT, "WATERFALL_MIST", "WATERFALL_MIST_FALLBACK", "mistLayer"),
        new ModLayer(SOFT, "VANILLA_PUFF", "WATERFALL_MIST_FALLBACK", "vanillaPuffLayer"),
        new ModLayer(SOFT, "FLAME", "FLAME_FALLBACK", "flameLayer"),
        new ModLayer(SOFT, "EYE_FLAME", null, "eyeFlameLayer")
    };
    private static final int LAYER_COUNT = LAYERS.length + MOD_LAYERS.length;
    private static @Nullable Layer[] primaryLayers;
    private static @Nullable Layer[] fallbackLayers;
    private static @Nullable Method[] selectors;

    public interface SpriteAccess {
        TextureAtlasSprite flashback$particleSprite();
    }

    private record Quad(int layer, Identifier sprite, float[] values, int color, int light) {}
    private record Snapshot(Vec3 camera, List<Quad> quads) {}
    private record Cached(Sample sample, @Nullable Snapshot state) {}

    public static final class Frame {
        private final Vec3 camera;
        private final boolean recording;
        private final EnumMap<Source, List<Quad>> recordingQuads = new EnumMap<>(Source.class);
        private final EnumMap<Source, Snapshot> replayQuads = new EnumMap<>(Source.class);
        private @Nullable Source source;
        private @Nullable SpriteAccess particle;

        private Frame(Vec3 camera, boolean recording) {
            this.camera = camera;
            this.recording = recording;
        }
    }

    private AmbientParticleFrames() {}

    public static @Nullable Frame begin(Camera camera) {
        if (!RecordedEnvironment.active()) return null;
        initialiseLayers();
        boolean recording = Flashback.RECORDER != null && !Flashback.isInReplay();
        var frame = new Frame(camera.position(), recording);
        for (Source source : SOURCES) {
            if (!source.loaded) continue;
            if (recording) frame.recordingQuads.put(source, new ArrayList<>());
            else {
                var sample = RecordedEnvironment.sample(source.track, 2.0);
                if (sample == null) continue;
                var cached = cache.get(source);
                if (cached == null || cached.sample != sample) {
                    cached = new Cached(sample, decode(sample.values()));
                    cache.put(source, cached);
                }
                if (cached.state != null) frame.replayQuads.put(source, cached.state);
            }
        }
        if (frame.recordingQuads.isEmpty() && frame.replayQuads.isEmpty()) return null;
        active.set(frame);
        return frame;
    }

    public static void abort() {
        active.remove();
    }

    public static boolean extracting() {
        return active.get() != null;
    }

    public static void extractParticle(SingleQuadParticle particle, Runnable draw) {
        var frame = active.get();
        if (frame == null) {
            draw.run();
            return;
        }
        var previousSource = frame.source;
        var previousParticle = frame.particle;
        try {
            frame.source = source(particle);
            frame.particle = (SpriteAccess)particle;
            draw.run();
        } finally {
            frame.source = previousSource;
            frame.particle = previousParticle;
        }
    }

    private static @Nullable Source source(Particle particle) {
        var owner = OWNER.get(particle.getClass());
        if (!owner.classifyRipple || rippleUnavailable) return owner.source;
        try {
            if (rippleClassify == null) rippleClassify = Class.forName("com.noslow.ripple.RippleParticleKind")
                .getMethod("fromParticle", Particle.class);
            return rippleClassify.invoke(null, particle) == null ? null : Source.RIPPLE;
        } catch (ReflectiveOperationException | LinkageError error) {
            rippleUnavailable = true;
            Flashback.LOGGER.warn("Could not classify Ripple particles for replay", error);
            return null;
        }
    }

    /** Returns true only if a recorded quad will replace this native draw. */
    public static boolean quad(Layer layer, float x, float y, float z, float qx, float qy, float qz, float qw,
                               float size, float u0, float u1, float v0, float v1, int color, int light) {
        var frame = active.get();
        if (frame == null || frame.source == null || frame.particle == null) return false;
        int index = layerIndex(layer);
        var sprite = frame.particle.flashback$particleSprite();
        if (index < 0 || sprite == null || !sprite.atlasLocation().equals(layer.textureAtlasLocation())) return false;
        if (!frame.recording) return frame.replayQuads.containsKey(frame.source);
        var quads = frame.recordingQuads.get(frame.source);
        if (quads.size() <= MAX_QUADS) {
            float du = sprite.getU1() - sprite.getU0();
            float dv = sprite.getV1() - sprite.getV0();
            if (du == 0f || dv == 0f) return false;
            float[] values = {x,y,z,qx,qy,qz,qw,size,(u0-sprite.getU0())/du,(u1-sprite.getU0())/du,
                (v0-sprite.getV0())/dv,(v1-sprite.getV0())/dv};
            quads.add(new Quad(index, sprite.contents().name(), values, color, light));
        }
        return false;
    }

    private static int layerIndex(Layer layer) {
        for (int i = 0; i < LAYERS.length; i++) if (LAYERS[i].equals(layer)) return i;
        for (int i = 0; i < MOD_LAYERS.length; i++) {
            if (layer.equals(primaryLayers[i]) || layer.equals(fallbackLayers[i])) return LAYERS.length + i;
        }
        return -1;
    }

    private static void initialiseLayers() {
        if (primaryLayers != null) return;
        primaryLayers = new Layer[MOD_LAYERS.length];
        fallbackLayers = new Layer[MOD_LAYERS.length];
        selectors = new Method[MOD_LAYERS.length];
        for (int i = 0; i < MOD_LAYERS.length; i++) {
            var layer = MOD_LAYERS[i];
            if (!(layer.owner.equals(SOFT) ? Source.SURROUNDINGS.loaded : Source.RAIN.loaded)) continue;
            try {
                primaryLayers[i] = layer.find(layer.field);
                fallbackLayers[i] = layer.find(layer.fallback);
                if (layer.selector != null) selectors[i] = Class.forName(layer.owner).getMethod(layer.selector);
            } catch (ReflectiveOperationException | LinkageError error) {
                Flashback.LOGGER.warn("Could not access optional particle layer {}", layer.field, error);
            }
        }
    }

    private static Layer[] playbackLayers() {
        var result = java.util.Arrays.copyOf(LAYERS, LAYER_COUNT);
        for (int i = 0; i < MOD_LAYERS.length; i++) {
            Layer layer = primaryLayers[i];
            try {
                if (selectors[i] != null) layer = (Layer)selectors[i].invoke(null);
            } catch (ReflectiveOperationException | LinkageError error) {
                selectors[i] = null;
                primaryLayers[i] = layer = fallbackLayers[i];
                Flashback.LOGGER.warn("Could not select the active particle layer", error);
            }
            result[LAYERS.length + i] = layer;
        }
        return result;
    }

    public static void finish(Frame frame, ParticlesRenderState particles, boolean render) {
        if (!render) return;
        if (frame.recording) {
            frame.recordingQuads.forEach((source, quads) -> RecordedEnvironment.capture(source.track, 0.48,
                () -> encode(frame.camera, quads)));
            return;
        }
        var state = new QuadParticleRenderState();
        var layers = playbackLayers();
        var textures = Minecraft.getInstance().getTextureManager();
        for (var snapshot : frame.replayQuads.values()) {
            Vec3 delta = snapshot.camera.subtract(frame.camera);
            for (Quad quad : snapshot.quads) {
                Layer layer = layers[quad.layer];
                if (layer == null) continue;
                if (!(textures.getTexture(layer.textureAtlasLocation()) instanceof TextureAtlas atlas)) continue;
                var sprite = atlas.getSprite(quad.sprite);
                if (sprite == atlas.missingSprite()) continue;
                var v = quad.values;
                float du = sprite.getU1() - sprite.getU0(), dv = sprite.getV1() - sprite.getV0();
                state.add(layer, (float)(v[0]+delta.x), (float)(v[1]+delta.y), (float)(v[2]+delta.z),
                    v[3], v[4], v[5], v[6], v[7], sprite.getU0()+du*v[8], sprite.getU0()+du*v[9],
                    sprite.getV0()+dv*v[10], sprite.getV0()+dv*v[11], quad.color, quad.light);
            }
        }
        if (!state.isEmpty()) particles.add(state);
    }

    private static float[] encode(Vec3 camera, List<Quad> quads) {
        if (quads.isEmpty()) return EMPTY;
        if (quads.size() > MAX_QUADS) return OVERFLOW;
        try {
            var buffer = new ByteArrayOutputStream();
            var data = new DataOutputStream(buffer);
            data.writeDouble(camera.x);
            data.writeDouble(camera.y);
            data.writeDouble(camera.z);
            int count = quads.size();
            data.writeShort(COMPACT | count);
            var sprites = new LinkedHashMap<Identifier, Integer>();
            var rows = ByteBuffer.allocate(count * QUAD_BYTES);
            for (Quad quad : quads) {
                rows.put((byte)quad.layer);
                rows.putShort((short)(int)sprites.computeIfAbsent(quad.sprite, id -> sprites.size()));
                for (float value : quad.values) rows.putFloat(value);
                rows.putInt(quad.color);
                rows.putInt(quad.light);
            }
            data.writeShort(sprites.size());
            for (Identifier sprite : sprites.keySet()) data.writeUTF(sprite.toString());
            // Group equal byte positions so repeated quaternion, UV and light data compress together.
            byte[] columns = new byte[rows.capacity()];
            for (int col = 0; col < QUAD_BYTES; col++) {
                for (int row = 0; row < count; row++) columns[col * count + row] = rows.get(row * QUAD_BYTES + col);
            }
            data.write(columns);
            var encoded = EnvironmentBytes.encode(buffer.toByteArray(), MAX_COMPRESSED_BYTES);
            return encoded == null ? OVERFLOW : encoded;
        } catch (IOException error) {
            return OVERFLOW;
        }
    }

    private static @Nullable Snapshot decode(float[] values) {
        if (values.length == 1) return values[0] == 0 ? new Snapshot(Vec3.ZERO, List.of()) : null;
        try {
            var data = new DataInputStream(new ByteArrayInputStream(EnvironmentBytes.decode(values, MAX_BYTES, MAX_COMPRESSED_BYTES)));
            var camera = new Vec3(data.readDouble(), data.readDouble(), data.readDouble());
            if (!Double.isFinite(camera.x) || !Double.isFinite(camera.y) || !Double.isFinite(camera.z)) return null;
            int count = data.readUnsignedShort();
            if ((count & COMPACT) != 0) return decodeCompact(camera, count & ~COMPACT, data);
            if (count > MAX_QUADS) return null;
            var quads = new ArrayList<Quad>(count);
            for (int i = 0; i < count; i++) {
                int kind = data.readUnsignedByte();
                Identifier sprite = Identifier.tryParse(data.readUTF());
                if (kind >= LAYER_COUNT || sprite == null) return null;
                float[] v = new float[12];
                for (int j = 0; j < v.length; j++) {
                    v[j] = data.readFloat();
                    if (!Float.isFinite(v[j])) return null;
                }
                quads.add(new Quad(kind, sprite, v, data.readInt(), data.readInt()));
            }
            return data.available() == 0 ? new Snapshot(camera, quads) : null;
        } catch (IOException error) {
            return null;
        }
    }

    private static @Nullable Snapshot decodeCompact(Vec3 camera, int count, DataInputStream data) throws IOException {
        if (count < 1 || count > MAX_QUADS) return null;
        int spriteCount = data.readUnsignedShort();
        if (spriteCount < 1 || spriteCount > count) return null;
        var sprites = new Identifier[spriteCount];
        for (int i = 0; i < sprites.length; i++) {
            sprites[i] = Identifier.tryParse(data.readUTF());
            if (sprites[i] == null) return null;
        }
        int size = count * QUAD_BYTES;
        if (data.available() != size) return null;
        byte[] columns = data.readNBytes(size);
        var rows = ByteBuffer.allocate(size);
        for (int col = 0; col < QUAD_BYTES; col++) {
            for (int row = 0; row < count; row++) rows.put(row * QUAD_BYTES + col, columns[col * count + row]);
        }
        var quads = new ArrayList<Quad>(count);
        for (int i = 0; i < count; i++) {
            int layer = rows.get() & 255;
            int sprite = rows.getShort() & 65535;
            if (layer >= LAYER_COUNT || sprite >= sprites.length) return null;
            var vertices = new float[12];
            for (int j = 0; j < vertices.length; j++) {
                vertices[j] = rows.getFloat();
                if (!Float.isFinite(vertices[j])) return null;
            }
            quads.add(new Quad(layer, sprites[sprite], vertices, rows.getInt(), rows.getInt()));
        }
        return new Snapshot(camera, quads);
    }
}
