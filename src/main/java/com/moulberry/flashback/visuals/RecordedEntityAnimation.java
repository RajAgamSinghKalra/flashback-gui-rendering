package com.moulberry.flashback.visuals;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.io.ReplayCameraTracks;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

public final class RecordedEntityAnimation {
    private static final int MAX_VALUES = 4096;
    static final int AMBIENT_QUAD_VALUES = 32768;

    public enum Track {
        BETTER_COMBAT, CAT_FIGHT, REACTION_LEFT_EYE, REACTION_RIGHT_EYE,
        FOX_MODEL, AMBIENT_SOUND, SLIME_WALK, SLIME_SQUISH, SQUID_MOVEMENT,
        REACTION_LEFT_GLOW, REACTION_RIGHT_GLOW, REACTION_ACTION, REACTION_ADVANCEMENT,
        REACTION_LEFT_BROW, REACTION_RIGHT_BROW, BETTER_COMBAT_FIRST_PERSON, BETTER_COMBAT_PHASE,
        PUNCHY_LEFT_ITEM_DRAW, PUNCHY_RIGHT_ITEM_DRAW,
        LIVING_WIND, MC2_FOLIAGE_CONTACTS, KJ_WIND, KJ_TRAIL, RUSTLING_LEAVES, RUSTLING_LITTER, KJ_WIND_HEADING,
        MC2_FOLIAGE_LIGHT, SURROUNDINGS_PARTICLES, PARTICLE_RAIN_QUADS, SUBTLE_PARTICLES,
        WORLD_ALIVE_PARTICLES, RIPPLE_PARTICLES, IMMERSIVE_VFX_QUADS,
        LIVING_HORIZONS_SKY, SMOOTH_SKIES, WAYLIGHT_LANTERN, TRAVELER_BELT, TRAVELER_SWING,
        GLASS_RAIN_FILM, GLASS_TOP_FILM, GLASS_SNOW_FILM, TRAVELER_LIGHT, DISPLAY_TRANSFORM,
        PLAYFUL_CAT_EVENT, PLAYFUL_CAT_POSE, VILLAGER_NEWS, SPREZ_TERRAIN_MODE
    }

    public record Key(UUID actor, Track track) {}

    public record Sample(double time, Key key, String variant, float[] values) {
        public void write(FriendlyByteBuf buffer) {
            buffer.writeDouble(time);
            buffer.writeUUID(key.actor);
            buffer.writeVarInt(key.track.ordinal());
            buffer.writeUtf(variant, 256);
            buffer.writeVarInt(values.length);
            for (float value : values) buffer.writeFloat(value);
        }

        public static @Nullable Sample read(FriendlyByteBuf buffer) {
            double time = buffer.readDouble();
            UUID actor = buffer.readUUID();
            int track = buffer.readVarInt();
            String variant = buffer.readUtf(256);
            int length = buffer.readVarInt();
            int limit = track < 0 || track >= Track.values().length ? MAX_VALUES : limit(Track.values()[track]);
            if (length < 0 || length > limit || length > buffer.readableBytes() / Float.BYTES) {
                throw new IllegalArgumentException("Invalid entity animation sample size");
            }
            float[] values = new float[length];
            boolean finite = Double.isFinite(time);
            for (int index = 0; index < length; index++) {
                values[index] = buffer.readFloat();
                finite &= Float.isFinite(values[index]);
            }
            if (!finite || track < 0 || track >= Track.values().length) return null;
            return new Sample(time, new Key(actor, Track.values()[track]), variant, values);
        }
    }

    private RecordedEntityAnimation() {}

    public static void capture(UUID actor, Track track, String variant, boolean event, float... values) {
        var recorder = Flashback.RECORDER;
        if (recorder == null || Flashback.isInReplay() || !valid(track, variant, values)) return;
        float partial = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Key key = new Key(actor, track);
        double time = recorder.reserveEntityAnimationSample(key, partial, event);
        if (Double.isFinite(time)) recorder.addEntityAnimationSample(new Sample(time, key, variant, values));
    }

    static boolean valid(Track track, String variant, float[] values) {
        if (values.length > limit(track) || variant.length() > 256) return false;
        for (float value : values) if (!Float.isFinite(value)) return false;
        return true;
    }

    private static int limit(Track track) {
        return switch (track) {
            case SURROUNDINGS_PARTICLES, PARTICLE_RAIN_QUADS, SUBTLE_PARTICLES, WORLD_ALIVE_PARTICLES,
                RIPPLE_PARTICLES, GLASS_RAIN_FILM, GLASS_TOP_FILM, GLASS_SNOW_FILM -> AMBIENT_QUAD_VALUES;
            case KJ_TRAIL, RUSTLING_LEAVES, RUSTLING_LITTER, MC2_FOLIAGE_LIGHT, IMMERSIVE_VFX_QUADS -> 16384;
            default -> MAX_VALUES;
        };
    }

    public static List<Sample> samples(Key key, double time) {
        var server = Flashback.getReplayServer();
        if (server == null) return List.of();
        return server.getCameraTracks(time).entityAnimations().getOrDefault(key, List.of());
    }

    public static @Nullable Sample latest(UUID actor, Track track, double time, double maxAge) {
        var samples = samples(new Key(actor, track), time);
        int index = ReplayCameraTracks.upperBound(samples, time, Sample::time) - 1;
        if (index < 0) return null;
        var sample = samples.get(index);
        return time - sample.time <= maxAge ? sample : null;
    }

    public static float @Nullable [] pose(UUID actor, Track track, String variant, int size) {
        double time = CameraStateHandler.currentReplaySampleTime(0);
        var samples = samples(new Key(actor, track), time);
        int next = ReplayCameraTracks.upperBound(samples, time, Sample::time);
        Sample before = next > 0 ? samples.get(next - 1) : null;
        Sample after = next < samples.size() ? samples.get(next) : null;
        if (!matches(before, variant, size, time)) before = null;
        if (!matches(after, variant, size, time)) after = null;
        if (before == null) return after == null ? null : after.values;
        if (after == null || after.time - before.time > 1.25) return before.values;
        if (track == Track.PUNCHY_LEFT_ITEM_DRAW || track == Track.PUNCHY_RIGHT_ITEM_DRAW) {
            return time - before.time <= after.time - time ? before.values : after.values;
        }
        float amount = (float)((time - before.time) / (after.time - before.time));
        float[] values = new float[size];
        for (int i = 0; i < size; i++) {
            if (track == Track.FOX_MODEL && i % 10 == 9) values[i] = before.values[i];
            else if (track == Track.FOX_MODEL && i % 10 >= 3 && i % 10 <= 5) {
                values[i] = before.values[i] + (float)Math.IEEEremainder(after.values[i] - before.values[i], 2 * Math.PI) * amount;
            } else values[i] = Mth.lerp(amount, before.values[i], after.values[i]);
        }
        if (track == Track.DISPLAY_TRANSFORM && size == 14) {
            interpolateRotation(before.values, after.values, values, 3, amount);
            interpolateRotation(before.values, after.values, values, 10, amount);
        }
        return values;
    }

    private static void interpolateRotation(float[] before, float[] after, float[] target, int index, float amount) {
        var start = new org.joml.Quaternionf(before[index], before[index + 1], before[index + 2], before[index + 3]);
        var end = new org.joml.Quaternionf(after[index], after[index + 1], after[index + 2], after[index + 3]);
        start.slerp(end, amount).normalize();
        target[index] = start.x;
        target[index + 1] = start.y;
        target[index + 2] = start.z;
        target[index + 3] = start.w;
    }

    private static boolean matches(@Nullable Sample sample, String variant, int size, double time) {
        return sample != null && sample.values.length == size && sample.variant.equals(variant)
            && Math.abs(sample.time - time) <= 1.0;
    }
}
