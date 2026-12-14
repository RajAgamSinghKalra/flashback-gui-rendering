package com.moulberry.flashback.compat;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.visuals.RecordedEntityAnimation.Track;
import com.moulberry.flashback.visuals.RecordedEnvironment;
import net.fabricmc.loader.api.FabricLoader;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** Restores the resolved wind before the native API and renderers sample it. */
public final class LivingWindReplay {
    private static final boolean INSTALLED = FabricLoader.getInstance().isModLoaded("livingwind");
    private static Binding binding;
    private static boolean unavailable;

    private record Binding(Field[] scalars, Field[] flags, Method strength, Method direction, Method turbulence, Method hasState) {}

    private LivingWindReplay() {}

    public static void capture() {
        if (!INSTALLED || unavailable || Flashback.RECORDER == null) return;
        RecordedEnvironment.capture(Track.LIVING_WIND, 0.8, LivingWindReplay::captureState);
    }

    private static float[] captureState() {
        try {
            Binding state = bind();
            float[] values = new float[state.scalars.length + state.flags.length];
            for (int i = 0; i < state.scalars.length; i++) values[i] = state.scalars[i].getFloat(null);
            values[2] = (float)state.strength.invoke(null);
            values[3] = (float)state.direction.invoke(null);
            values[4] = (float)state.turbulence.invoke(null);
            for (int i = 0; i < state.flags.length; i++) values[state.scalars.length + i] = state.flags[i].getBoolean(null) ? 1 : 0;
            values[values.length - 1] = (boolean)state.hasState.invoke(null) ? 1 : 0;
            // The API masks wind in disabled dimensions, while the backing fields also serve the native weather code.
            if (values[values.length - 2] == 1) {
                values[2] = state.scalars[2].getFloat(null);
                values[3] = state.scalars[3].getFloat(null);
            }
            return values;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            disable(error);
            return new float[0];
        }
    }

    public static boolean restore() {
        if (!INSTALLED || unavailable) return false;
        var sample = RecordedEnvironment.sample(Track.LIVING_WIND, 2.5);
        if (sample == null) return false;
        try {
            Binding state = bind();
            float[] values = sample.values();
            if (values.length != state.scalars.length + state.flags.length) return false;
            for (int i = 0; i < state.scalars.length; i++) state.scalars[i].setFloat(null, values[i]);
            for (int i = 0; i < state.flags.length; i++) state.flags[i].setBoolean(null, values[state.scalars.length + i] != 0);
            return true;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            disable(error);
            return false;
        }
    }

    private static Binding bind() throws ReflectiveOperationException {
        if (binding != null) return binding;
        var type = Class.forName("com.macatmovie.livingwind.client.ClientWindState");
        var api = Class.forName("com.macatmovie.livingwind.api.ClientWindApi");
        var scalars = fields(type, "targetStrength", "targetDirection", "currentStrength", "currentDirection", "turbulence",
            "gustStrength", "directionInstability", "exposure", "altitudeMultiplier", "biomeWeight", "biomeWeightTarget",
            "altitudeMinMultiplier", "altitudeMaxMultiplier");
        var flags = fields(type, "windyPeriod", "stormFront", "playerInOverworld", "altitudeScalingEnabled", "dimensionWindDisabled", "hasServerState");
        return binding = new Binding(scalars, flags, api.getMethod("globalStrength"), api.getMethod("directionDegrees"),
            api.getMethod("turbulence"), api.getMethod("hasWindState"));
    }

    private static Field[] fields(Class<?> type, String... names) throws ReflectiveOperationException {
        Field[] fields = new Field[names.length];
        for (int i = 0; i < names.length; i++) {
            fields[i] = type.getDeclaredField(names[i]);
            fields[i].setAccessible(true);
        }
        return fields;
    }

    private static void disable(Throwable error) {
        unavailable = true;
        Flashback.LOGGER.warn("Living Wind replay state unavailable", error);
    }
}
