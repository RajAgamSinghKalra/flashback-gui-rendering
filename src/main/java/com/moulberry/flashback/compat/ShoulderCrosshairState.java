package com.moulberry.flashback.compat;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.packet.CameraPresentation.Shoulder;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

public final class ShoulderCrosshairState {
    private static final boolean LOADED = FabricLoader.getInstance().isModLoaded("shouldersurfing");
    private static boolean attempted;
    private static @Nullable Adapter adapter;

    private record Adapter(Object renderer, Field offset, Field dynamic, Field visible, Field obstructed,
                           Field indicator, Method x, Method y, Constructor<?> point) {}

    private static @Nullable Adapter adapter() throws ReflectiveOperationException {
        if (!LOADED || attempted) return adapter;
        attempted = true;
        var shoulder = Class.forName("com.github.exopandora.shouldersurfing.client.ShoulderSurfing");
        Object instance = shoulder.getMethod("getInstance").invoke(null);
        Object renderer = shoulder.getMethod("getCrosshairRenderer").invoke(instance);
        var type = renderer.getClass();
        Field offset = field(type, "crosshairOffset");
        Class<?> point = offset.getType();
        adapter = new Adapter(renderer, offset, field(type, "isCrosshairDynamic"), field(type, "isCrosshairVisible"),
            field(type, "isObstructionCrosshairVisible"), field(type, "isObstructionIndicatorVisible"),
            point.getMethod("x"), point.getMethod("y"), point.getConstructor(float.class, float.class));
        return adapter;
    }

    private static Field field(Class<?> type, String name) throws NoSuchFieldException {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    public static @Nullable Shoulder capture() {
        try {
            var a = adapter();
            if (a == null) return null;
            Object point = a.offset.get(a.renderer);
            int flags = (point != null ? Shoulder.OFFSET : 0) | (a.dynamic.getBoolean(a.renderer) ? Shoulder.DYNAMIC : 0)
                | (a.visible.getBoolean(a.renderer) ? Shoulder.VISIBLE : 0) | (a.obstructed.getBoolean(a.renderer) ? Shoulder.OBSTRUCTED : 0)
                | (a.indicator.getBoolean(a.renderer) ? Shoulder.INDICATOR : 0);
            var window = Minecraft.getInstance().getWindow();
            float x = point == null ? 0f : (float)a.x.invoke(point) / Math.max(1, window.getGuiScaledWidth());
            float y = point == null ? 0f : (float)a.y.invoke(point) / Math.max(1, window.getGuiScaledHeight());
            return new Shoulder(flags, x, y);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            disable(e);
            return null;
        }
    }

    public static boolean restore(Shoulder state) {
        try {
            var a = adapter();
            if (a == null) return false;
            var window = Minecraft.getInstance().getWindow();
            a.offset.set(a.renderer, state.has(Shoulder.OFFSET) ? a.point.newInstance(
                state.x() * window.getGuiScaledWidth(), state.y() * window.getGuiScaledHeight()) : null);
            a.dynamic.setBoolean(a.renderer, state.has(Shoulder.DYNAMIC));
            a.visible.setBoolean(a.renderer, state.has(Shoulder.VISIBLE));
            a.obstructed.setBoolean(a.renderer, state.has(Shoulder.OBSTRUCTED));
            a.indicator.setBoolean(a.renderer, state.has(Shoulder.INDICATOR));
            return true;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            disable(e);
            return false;
        }
    }

    private static void disable(Throwable error) {
        adapter = null;
        Flashback.LOGGER.warn("Shoulder Surfing crosshair capture or playback is unavailable", error);
    }
}
