package com.moulberry.flashback.compat;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.packet.CameraPresentation.Focus;
import net.fabricmc.loader.api.FabricLoader;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;

public final class CinematicFocusState {
    private static final boolean LOADED = FabricLoader.getInstance().isModLoaded("ji-afk-cinematic");
    private static boolean attempted;
    private static @Nullable Adapter adapter;

    private record Adapter(Method current, Method optics, Method generation, Method depth, Method distance,
                           Method halfWidth, Method radius, Method opacity, Constructor<?> frame, Constructor<?> snapshot) {}

    private static @Nullable Adapter adapter() throws ReflectiveOperationException {
        if (!LOADED || attempted) return adapter;
        attempted = true;
        var scene = Class.forName("com.ji.afkcinematic.focus.FocusScene");
        Method current = scene.getMethod("current");
        Class<?> snapshot = current.getReturnType();
        Method optics = snapshot.getMethod("optics");
        Class<?> frame = optics.getReturnType();
        adapter = new Adapter(current, optics, snapshot.getMethod("generation"), snapshot.getMethod("depthFocus"),
            frame.getMethod("distance"), frame.getMethod("sharpHalfWidth"), frame.getMethod("radius1080"),
            frame.getMethod("opacity"), frame.getConstructor(double.class, double.class, double.class, double.class),
            snapshot.getConstructor(frame, long.class, boolean.class));
        return adapter;
    }

    public static @Nullable Focus capture() {
        try {
            var a = adapter();
            if (a == null) return null;
            Object snapshot = a.current.invoke(null);
            Object frame = a.optics.invoke(snapshot);
            float radius = ((Number)a.radius.invoke(frame)).floatValue();
            float opacity = ((Number)a.opacity.invoke(frame)).floatValue();
            if (!(radius > 0f && opacity > 0f)) return null;
            return new Focus(((Number)a.distance.invoke(frame)).floatValue(), ((Number)a.halfWidth.invoke(frame)).floatValue(),
                radius, opacity, (long)a.generation.invoke(snapshot), (boolean)a.depth.invoke(snapshot));
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            disable(e);
            return null;
        }
    }

    public static @Nullable Object restore(Focus state) {
        try {
            var a = adapter();
            if (a == null) return null;
            Object frame = a.frame.newInstance((double)state.distance(), (double)state.halfWidth(),
                (double)state.radius(), (double)state.opacity());
            return a.snapshot.newInstance(frame, state.generation(), state.depth());
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            disable(e);
            return null;
        }
    }

    private static void disable(Throwable error) {
        adapter = null;
        Flashback.LOGGER.warn("Ji AFK Cinematic optical focus capture or playback is unavailable", error);
    }
}
