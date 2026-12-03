package com.moulberry.flashback.compat;

import com.moulberry.flashback.Flashback;
import net.fabricmc.loader.api.FabricLoader;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;

public final class ReplayMenuCompatibility {
    private static final Method REFRESH_DYNAMIC_FPS = dynamicFpsRefresh();

    public static void refreshBackgroundMode() {
        if (REFRESH_DYNAMIC_FPS == null) return;
        try {
            REFRESH_DYNAMIC_FPS.invoke(null);
        } catch (ReflectiveOperationException e) {
            Flashback.LOGGER.warn("Could not refresh Dynamic FPS after changing export state", e);
        }
    }

    private static Method dynamicFpsRefresh() {
        if (!FabricLoader.getInstance().isModLoaded("dynamic_fps")) return null;
        try {
            var method = Class.forName("dynamic_fps.impl.DynamicFPSMod", false, ReplayMenuCompatibility.class.getClassLoader())
                .getDeclaredMethod("checkForStateChanges");
            method.setAccessible(true);
            return method;
        } catch (ReflectiveOperationException | LinkageError e) {
            Flashback.LOGGER.warn("Could not bind Dynamic FPS export lifecycle", e);
            return null;
        }
    }

    private static class Effects {
        private static final Field[] ACTIVE = {
            field("perception", "it.hurts.octostudios.perception.common.modules.shake.ShakeManager", "SHAKES"),
            field("shatterlib", "it.hurts.shatterbyte.shatterlib.module.camera_shake.CameraShakeManager", "SHAKES"),
            field("shatterlib", "it.hurts.shatterbyte.shatterlib.module.chromatic_aberration.ChromaticAberrationManager", "CHROMATIC_ABERRATIONS")
        };
        private static final Field TRAIL_BUFFERS = trailBuffers();
        private static final TrailMethods TRAIL_METHODS = trailMethods();

        private static Field field(String mod, String type, String name) {
            if (!FabricLoader.getInstance().isModLoaded(mod)) return null;
            try {
                return Class.forName(type, false, ReplayMenuCompatibility.class.getClassLoader()).getField(name);
            } catch (ReflectiveOperationException | LinkageError e) {
                Flashback.LOGGER.warn("Could not bind replay effect cleanup for {}", type, e);
                return null;
            }
        }

        private static Field trailBuffers() {
            if (!FabricLoader.getInstance().isModLoaded("shatterlib")) return null;
            try {
                var field = Class.forName("it.hurts.shatterbyte.shatterlib.module.particle.ShatterRenderManager",
                    false, ReplayMenuCompatibility.class.getClassLoader()).getDeclaredField("map");
                field.setAccessible(true);
                return field;
            } catch (ReflectiveOperationException | LinkageError e) {
                Flashback.LOGGER.warn("Could not bind replay trail buffers", e);
                return null;
            }
        }

        private static TrailMethods trailMethods() {
            if (TRAIL_BUFFERS == null) return null;
            try {
                var loader = ReplayMenuCompatibility.class.getClassLoader();
                var buffer = Class.forName("it.hurts.shatterbyte.shatterlib.module.particle.trail.TrailBuffer", false, loader);
                var provider = Class.forName("it.hurts.shatterbyte.shatterlib.module.particle.trail.TrailProvider", false, loader);
                return new TrailMethods(buffer.getMethod("clear"), buffer.getMethod("renderTick", provider, float.class));
            } catch (ReflectiveOperationException | LinkageError e) {
                Flashback.LOGGER.warn("Could not bind replay trail cleanup", e);
                return null;
            }
        }
    }

    private record TrailMethods(Method clear, Method sample) {}

    public static void clearTransientEffects() {
        for (Field field : Effects.ACTIVE) {
            if (field == null) continue;
            try {
                ((Map<?, ?>) field.get(null)).clear();
            } catch (IllegalAccessException e) {
                Flashback.LOGGER.warn("Could not clear replay effects from {}", field.getDeclaringClass().getName(), e);
            }
        }
    }

    public static void updateTrailHistory(boolean clear) {
        var methods = Effects.TRAIL_METHODS;
        if (methods == null) return;
        try {
            var buffers = (Map<?, ?>) Effects.TRAIL_BUFFERS.get(null);
            for (var entry : buffers.entrySet()) {
                Object buffer = entry.getValue();
                if (!methods.clear().getDeclaringClass().isInstance(buffer)) continue;
                if (clear) {
                    methods.clear().invoke(buffer);
                } else {
                    Object provider = entry.getKey();
                    if (provider != null) methods.sample().invoke(buffer, provider, 1f);
                }
            }
        } catch (ReflectiveOperationException e) {
            Flashback.LOGGER.warn("Could not update replay trail history", e);
        }
    }
}
