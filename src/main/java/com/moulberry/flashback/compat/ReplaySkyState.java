package com.moulberry.flashback.compat;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.IrisShaderCompatibility;
import com.moulberry.flashback.visuals.RecordedEntityAnimation.Sample;
import com.moulberry.flashback.visuals.RecordedEntityAnimation.Track;
import com.moulberry.flashback.visuals.RecordedEnvironment;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.util.RandomSource;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

public final class ReplaySkyState {
    private static final String HORIZONS = "dev.thekryzzz.livinghorizons.client.";
    private static final int METEOR_VALUES = 12;
    private static final int MAX_METEORS = 32;
    private static final String[] SKY_OPTIONS = {"fixSkyboxClipping", "lowerSkyVoidDarkness", "removeDarkSkyDisc",
        "removeSunriseAndSunsetColoring", "removeSkyInVoid", "clearSkies"};
    private static @Nullable Horizons horizons = bindHorizons();
    private static @Nullable Smooth smooth = bindSmooth();
    private static @Nullable Sample meteorSample;
    private static int meteorSeek = -1;
    private static boolean meteorShaders;

    private record Horizons(Field[] fields, Field meteors, Constructor<?> newMeteor, Field[] meteorFields) {}
    private record Smooth(Object handler, Method instance, Field distance, Field[] options) {}
    public interface Scope extends AutoCloseable {
        @Override void close();
    }
    private static final Scope EMPTY_SCOPE = () -> {};

    private ReplaySkyState() {}

    public static Scope prepare() {
        if (!RecordedEnvironment.active()) return EMPTY_SCOPE;
        if (!Flashback.isInReplay()) {
            if (smooth != null) RecordedEnvironment.capture(Track.SMOOTH_SKIES, 0.90, ReplaySkyState::captureSmooth);
            return EMPTY_SCOPE;
        }
        restoreHorizons();
        return applySmooth();
    }

    public static void captureHorizons() {
        if (horizons != null) RecordedEnvironment.capture(Track.LIVING_HORIZONS_SKY, 0.80, ReplaySkyState::snapshotHorizons);
    }

    private static float @Nullable [] snapshotHorizons() {
        var api = horizons;
        if (api == null) return null;
        try {
            var meteors = (List<?>)api.meteors.get(null);
            int count = Math.min(meteors.size(), MAX_METEORS);
            var result = new float[api.fields.length + count * METEOR_VALUES];
            int offset = 0;
            for (var field : api.fields) result[offset++] = field.getFloat(null);
            for (int i = 0; i < count; i++) {
                var meteor = meteors.get(i);
                for (int j = 0; j < 3; j++) {
                    Vector3f vector = (Vector3f)api.meteorFields[j].get(meteor);
                    result[offset++] = vector.x;
                    result[offset++] = vector.y;
                    result[offset++] = vector.z;
                }
                result[offset++] = api.meteorFields[3].getFloat(meteor);
                result[offset++] = api.meteorFields[4].getInt(meteor);
                result[offset++] = api.meteorFields[5].getInt(meteor);
            }
            return result;
        } catch (ReflectiveOperationException error) {
            horizons = null;
            Flashback.LOGGER.warn("Could not capture Living Horizons atmosphere", error);
            return null;
        }
    }

    public static void restoreHorizons() {
        var api = horizons;
        if (api == null || !Flashback.isInReplay()) return;
        var sample = RecordedEnvironment.sample(Track.LIVING_HORIZONS_SKY, 3);
        if (sample == null) return;
        float[] values = sample.values();
        int length = values.length - api.fields.length;
        if (length < 0 || length % METEOR_VALUES != 0 || length / METEOR_VALUES > MAX_METEORS) return;
        try {
            int offset = 0;
            for (var field : api.fields) field.setFloat(null, values[offset++]);
            var replay = Flashback.getReplayServer();
            int generation = replay == null ? -1 : replay.getSeekGeneration();
            boolean shaders = IrisShaderCompatibility.isShaderPackInUse();
            if (meteorSample == sample && meteorSeek == generation && meteorShaders == shaders) return;
            var restored = new ArrayList<>();
            while (offset < values.length) {
                Object meteor = api.newMeteor.newInstance(RandomSource.create(0));
                for (int i = 0; i < 3; i++) {
                    ((Vector3f)api.meteorFields[i].get(meteor)).set(values[offset], values[offset + 1], values[offset + 2]);
                    offset += 3;
                }
                api.meteorFields[3].setFloat(meteor, values[offset++]);
                api.meteorFields[4].setInt(meteor, (int)values[offset++]);
                api.meteorFields[5].setInt(meteor, (int)values[offset++]);
                restored.add(meteor);
            }
            @SuppressWarnings("unchecked")
            List<Object> meteors = (List<Object>)api.meteors.get(null);
            meteors.clear();
            meteors.addAll(restored);
            meteorSample = sample;
            meteorSeek = generation;
            meteorShaders = shaders;
        } catch (ReflectiveOperationException error) {
            horizons = null;
            Flashback.LOGGER.warn("Could not restore Living Horizons atmosphere", error);
        }
    }

    public static boolean hasRecordedMeteors() {
        return horizons != null && RecordedEnvironment.sample(Track.LIVING_HORIZONS_SKY, 3) != null;
    }

    private static float @Nullable [] captureSmooth() {
        var api = smooth;
        if (api == null) return null;
        try {
            var config = api.instance.invoke(api.handler);
            int flags = 0;
            for (int i = 0; i < api.options.length; i++) if (api.options[i].getBoolean(config)) flags |= 1 << i;
            return new float[]{api.distance.getInt(config), flags};
        } catch (ReflectiveOperationException error) {
            smooth = null;
            Flashback.LOGGER.warn("Could not capture Smooth Skies settings", error);
            return null;
        }
    }

    private static Scope applySmooth() {
        var api = smooth;
        if (api == null) return EMPTY_SCOPE;
        var sample = RecordedEnvironment.sample(Track.SMOOTH_SKIES, 3);
        if (sample == null || sample.values().length != 2) return EMPTY_SCOPE;
        try {
            Object config = api.instance.invoke(api.handler);
            int oldDistance = api.distance.getInt(config);
            int oldFlags = 0;
            for (int i = 0; i < api.options.length; i++) if (api.options[i].getBoolean(config)) oldFlags |= 1 << i;
            int savedFlags = oldFlags;
            applySmooth(api, config, (int)sample.values()[0], (int)sample.values()[1]);
            return () -> {
                try {
                    applySmooth(api, config, oldDistance, savedFlags);
                } catch (IllegalAccessException error) {
                    smooth = null;
                    Flashback.LOGGER.warn("Could not restore the local Smooth Skies settings", error);
                }
            };
        } catch (ReflectiveOperationException error) {
            smooth = null;
            Flashback.LOGGER.warn("Could not apply recorded Smooth Skies settings", error);
            return EMPTY_SCOPE;
        }
    }

    private static void applySmooth(Smooth api, Object config, int distance, int flags) throws IllegalAccessException {
        api.distance.setInt(config, distance);
        for (int i = 0; i < api.options.length; i++) api.options[i].setBoolean(config, (flags & 1 << i) != 0);
    }

    private static @Nullable Horizons bindHorizons() {
        if (!FabricLoader.getInstance().isModLoaded("livinghorizons")) return null;
        try {
            var fields = new ArrayList<Field>();
            fields.addAll(List.of(ReplayFields.fields(Class.forName(HORIZONS + "Atmosphere"), "cave", "caveO", "sunVisible",
                "sunVisibleO", "sunTarget", "dry", "dryO", "dryGoal", "cold", "coldO", "coldGoal", "snowstorm",
                "snowstormO", "duststorm", "duststormO", "wet", "wetO", "sheltered", "shelteredO")));
            fields.addAll(List.of(ReplayFields.fields(Class.forName(HORIZONS + "BiomeFog"), "r", "g", "b", "mist", "tint",
                "rO", "gO", "bO", "mistO", "tintO", "rGoal", "gGoal", "bGoal", "mistGoal", "tintGoal")));
            fields.addAll(List.of(ReplayFields.fields(Class.forName(HORIZONS + "GroundFog"), "floor", "floorTarget",
                "water", "density", "densityTarget")));
            Class<?> night = Class.forName(HORIZONS + "sky.NightSky");
            Class<?> meteor = Class.forName(HORIZONS + "sky.NightSky$Meteor");
            var constructor = meteor.getDeclaredConstructor(RandomSource.class);
            constructor.setAccessible(true);
            return new Horizons(fields.toArray(Field[]::new), ReplayFields.field(night, "METEORS"), constructor,
                ReplayFields.fields(meteor, "start", "along", "side", "travel", "life", "age"));
        } catch (ReflectiveOperationException | LinkageError error) {
            Flashback.LOGGER.warn("Could not bind the Living Horizons atmosphere adapter", error);
            return null;
        }
    }

    private static @Nullable Smooth bindSmooth() {
        if (!FabricLoader.getInstance().isModLoaded("smoothskies")) return null;
        try {
            Class<?> config = Class.forName("dev.microcontrollers.smoothskies.config.SmoothConfig");
            Class<?> handler = Class.forName("dev.isxander.yacl3.config.v2.api.ConfigClassHandler");
            return new Smooth(config.getField("CONFIG").get(null), handler.getMethod("instance"),
                config.getField("distance"), ReplayFields.fields(config, SKY_OPTIONS));
        } catch (ReflectiveOperationException | LinkageError error) {
            Flashback.LOGGER.warn("Could not bind the Smooth Skies config adapter", error);
            return null;
        }
    }
}
