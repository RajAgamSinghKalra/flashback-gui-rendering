package com.moulberry.flashback.compat;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.visuals.RecordedEntityAnimation.Sample;
import com.moulberry.flashback.visuals.RecordedEntityAnimation.Track;
import com.moulberry.flashback.visuals.RecordedEnvironment;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

public final class ReplayWaylight {
    private static final String PACKAGE = "com.soradotwav.waylight.";
    private static final int SIZE = 18;
    private static final @Nullable Native nativeApi = bind();
    private static @Nullable Sample cachedSample;
    private static @Nullable State cached;
    private static boolean failed;

    private record Native(Field controller, Field poseController, Field currentState, Field poseState, Field[] pose,
                          Method type, Method position, Method[] flags, Object[] types, Object[] positions,
                          Constructor<?> newState, Constructor<?> newPose, Field light, Field lightPosition) {}
    private record State(Object lantern, Object pose, int light, double x, double y, double z) {}

    private ReplayWaylight() {}

    public static boolean active() {
        return recorded() != null;
    }

    public static boolean recordedAvatar(Entity entity) {
        var replay = Flashback.getReplayServer();
        return replay != null && replay.getLocalPlayerId() == entity.getId() && active();
    }

    public static @Nullable Object state() {
        var sample = recorded();
        return sample == null ? null : sample.lantern;
    }

    public static @Nullable Object pose() {
        var sample = recorded();
        return sample == null ? null : sample.pose;
    }

    public static void afterLightUpdate(Object behavior) {
        if (nativeApi == null || failed || !RecordedEnvironment.active()) return;
        if (!Flashback.isInReplay()) {
            RecordedEnvironment.capture(Track.WAYLIGHT_LANTERN, 0.85, () -> capture(behavior));
            return;
        }
        var sample = recorded();
        if (sample == null) return;
        try {
            nativeApi.light.setInt(behavior, sample.light);
            ((Vector3d)nativeApi.lightPosition.get(behavior)).set(sample.x, sample.y, sample.z);
        } catch (ReflectiveOperationException error) {
            disable(error);
        }
    }

    private static float @Nullable [] capture(Object behavior) {
        try {
            Object controller = nativeApi.controller.get(behavior);
            Object poseController = nativeApi.poseController.get(behavior);
            Object state = nativeApi.currentState.get(controller);
            Object pose = nativeApi.poseState.get(poseController);
            var values = new float[SIZE];
            values[0] = ((Enum<?>)nativeApi.type.invoke(state)).ordinal();
            values[1] = ((Enum<?>)nativeApi.position.invoke(state)).ordinal();
            int bits = 0;
            for (int i = 0; i < nativeApi.flags.length; i++) if ((boolean)nativeApi.flags[i].invoke(state)) bits |= 1 << i;
            values[2] = bits;
            for (int i = 0; i < nativeApi.pose.length; i++) values[3 + i] = nativeApi.pose[i].getFloat(pose);
            values[11] = nativeApi.light.getInt(behavior);
            var position = (Vector3d)nativeApi.lightPosition.get(behavior);
            storePosition(values, 12, position.x);
            storePosition(values, 14, position.y);
            storePosition(values, 16, position.z);
            return values;
        } catch (ReflectiveOperationException error) {
            disable(error);
            return null;
        }
    }

    private static void storePosition(float[] data, int index, double coordinate) {
        data[index] = (float)coordinate;
        data[index + 1] = (float)(coordinate - data[index]);
    }

    private static @Nullable State recorded() {
        if (nativeApi == null || failed || !Flashback.isInReplay()) return null;
        var track = RecordedEnvironment.sample(Track.WAYLIGHT_LANTERN, 3);
        if (track == null || track.values().length != SIZE) return null;
        if (track != cachedSample) {
            cachedSample = track;
            cached = decode(track.values());
        }
        return cached;
    }

    private static @Nullable State decode(float[] values) {
        int type = (int)values[0], attachment = (int)values[1], bits = (int)values[2], luminance = (int)values[11];
        if (type < 0 || type >= nativeApi.types.length || attachment < 0 || attachment >= nativeApi.positions.length
            || bits < 0 || bits > 31 || luminance < 0 || luminance > 15) return null;
        try {
            Object state = nativeApi.newState.newInstance((bits & 1) != 0, nativeApi.types[type],
                nativeApi.positions[attachment], (bits & 2) != 0, (bits & 4) != 0, (bits & 8) != 0, (bits & 16) != 0);
            Object pose = nativeApi.newPose.newInstance();
            for (int i = 0; i < nativeApi.pose.length; i++) nativeApi.pose[i].setFloat(pose, values[3 + i]);
            return new State(state, pose, luminance, (double)values[12] + values[13],
                (double)values[14] + values[15], (double)values[16] + values[17]);
        } catch (ReflectiveOperationException error) {
            disable(error);
            return null;
        }
    }

    private static @Nullable Native bind() {
        if (!FabricLoader.getInstance().isModLoaded("waylight")) return null;
        try {
            Class<?> controller = Class.forName(PACKAGE + "lantern.VirtualLanternController");
            Class<?> poseController = Class.forName(PACKAGE + "render.LanternPoseController");
            Class<?> pose = Class.forName(PACKAGE + "render.LanternPoseController$PoseState");
            Class<?> state = Class.forName(PACKAGE + "lantern.VirtualLanternState");
            Class<?> type = Class.forName(PACKAGE + "lantern.LanternType");
            Class<?> position = Class.forName(PACKAGE + "lantern.LanternPosition");
            Class<?> light = Class.forName(PACKAGE + "integration.LambDynamicLightsAdapter$WaylightLanternBehavior");
            Method[] flags = {state.getMethod("enabled"), state.getMethod("lightActive"), state.getMethod("modelVisible"),
                state.getMethod("temporarilySuppressed"), state.getMethod("underwaterExtinguished")};
            return new Native(ReplayFields.field(light, "lanternController"), ReplayFields.field(light, "poseController"),
                ReplayFields.field(controller, "currentState"), ReplayFields.field(poseController, "poseState"),
                ReplayFields.fields(pose, "pitchAngle", "rollAngle", "yawLag", "bob", "prevPitchAngle",
                    "prevRollAngle", "prevYawLag", "prevBob"), state.getMethod("lanternType"), state.getMethod("lanternPosition"),
                flags, type.getEnumConstants(), position.getEnumConstants(), state.getConstructor(boolean.class,
                    type, position, boolean.class, boolean.class, boolean.class, boolean.class),
                pose.getConstructor(), ReplayFields.field(light, "luminance"), ReplayFields.field(light, "position"));
        } catch (ReflectiveOperationException | LinkageError error) {
            disable(error);
            return null;
        }
    }

    private static void disable(Throwable error) {
        failed = true;
        Flashback.LOGGER.warn("Could not use recorded Waylight lantern state", error);
    }
}
