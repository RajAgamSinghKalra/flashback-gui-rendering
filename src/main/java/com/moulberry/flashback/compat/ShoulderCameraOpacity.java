package com.moulberry.flashback.compat;

import com.moulberry.flashback.Flashback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Method;

public final class ShoulderCameraOpacity {
    private static final boolean LOADED = FabricLoader.getInstance().isModLoaded("shouldersurfing");
    private static boolean initialized;
    private static @Nullable Adapter adapter;

    private record Adapter(Object shoulder, Object config, Object renderer, Method shoulderActive,
                           Method transparencyEnabled, Method compute, Method rendering, Method entityState,
                           Method alpha) {}

    private static @Nullable Adapter getAdapter() throws ReflectiveOperationException {
        if (!LOADED || initialized) return adapter;
        initialized = true;
        var type = Class.forName("com.github.exopandora.shouldersurfing.client.ShoulderSurfing");
        var shoulder = type.getMethod("getInstance").invoke(null);
        var renderer = type.getMethod("getCameraEntityRenderer").invoke(shoulder);
        var rendererType = renderer.getClass();
        var config = type.getMethod("getClientConfig").invoke(shoulder);
        var playerConfig = config.getClass().getMethod("getPlayerConfig").invoke(config);
        var eventHooks = Class.forName("com.github.exopandora.shouldersurfing.client.EventHooks");
        adapter = new Adapter(shoulder, playerConfig, renderer, type.getMethod("isShoulderSurfing"),
            playerConfig.getClass().getMethod("isPlayerTransparencyEnabled"),
            eventHooks.getMethod("getCameraEntityAlpha", Entity.class, float.class),
            rendererType.getMethod("isRenderingCameraEntity"), rendererType.getMethod("getCameraEntityRenderState"),
            rendererType.getMethod("getCameraEntityAlpha"));
        return adapter;
    }

    public static float capture(@Nullable Entity actor, float partialTick) {
        if (actor == null) return 1f;
        try {
            var a = getAdapter();
            if (a != null && (boolean)a.shoulderActive.invoke(a.shoulder) && (boolean)a.transparencyEnabled.invoke(a.config)) {
                float value = (float)a.compute.invoke(null, actor, partialTick);
                if (Float.isFinite(value)) return Mth.clamp(value, 0f, 1f);
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            disable(e);
        }
        return 1f;
    }

    public static boolean needsTranslucentCape(AvatarRenderState state) {
        try {
            var a = getAdapter();
            return a != null && (boolean)a.rendering.invoke(a.renderer) && a.entityState.invoke(a.renderer) == state
                && (float)a.alpha.invoke(a.renderer) < 1f;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            disable(e);
            return false;
        }
    }

    private static void disable(Throwable error) {
        adapter = null;
        Flashback.LOGGER.warn("Shoulder Surfing camera entity transparency capture or playback is unavailable", error);
    }
}
