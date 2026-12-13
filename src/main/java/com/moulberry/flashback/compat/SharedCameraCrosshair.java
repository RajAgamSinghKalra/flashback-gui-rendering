package com.moulberry.flashback.compat;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.CameraType;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Method;

/** Scope the Shoulder Surfing predicates to the native crosshair draw. */
public final class SharedCameraCrosshair {
    private static final boolean LOADED = FabricLoader.getInstance().isModLoaded("shouldersurfing");
    private static boolean attempted;
    private static @Nullable Adapter adapter;
    private static boolean nativeCrosshair;

    private record Adapter(Object shoulder, Object renderer, Method active, Method visible, Method dynamic) {}

    private static @Nullable Adapter adapter() {
        if (attempted || !LOADED) return adapter;
        attempted = true;
        try {
            var type = Class.forName("com.github.exopandora.shouldersurfing.client.ShoulderSurfing");
            Object shoulder = type.getMethod("getInstance").invoke(null);
            Object renderer = type.getMethod("getCrosshairRenderer").invoke(shoulder);
            adapter = new Adapter(shoulder, renderer, type.getMethod("isShoulderSurfing"),
                renderer.getClass().getMethod("isCrosshairVisible"), renderer.getClass().getMethod("isCrosshairDynamic"));
        } catch (ReflectiveOperationException | LinkageError e) {
            com.moulberry.flashback.Flashback.LOGGER.warn("Could not read Shoulder Surfing crosshair state", e);
        }
        return adapter;
    }

    public static boolean shoulderActive() {
        var a = adapter();
        if (a == null) return false;
        try {
            return (boolean) a.active.invoke(a.shoulder);
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    public static boolean setNativeCrosshair(boolean active) {
        boolean previous = nativeCrosshair;
        nativeCrosshair = active;
        return previous;
    }

    public static @Nullable Boolean visibility(CameraType mode) {
        if (!nativeCrosshair) return null;
        var a = adapter();
        if (a == null) return null;
        try {
            return (boolean) a.visible.invoke(a.renderer);
        } catch (ReflectiveOperationException error) {
            return mode == CameraType.FIRST_PERSON;
        }
    }

    public static boolean hidesDebugCrosshair() {
        if (!nativeCrosshair) return false;
        var a = adapter();
        if (a == null) return false;
        try {
            return (boolean) a.dynamic.invoke(a.renderer);
        } catch (ReflectiveOperationException error) {
            return false;
        }
    }
}
