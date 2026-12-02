package com.moulberry.flashback.compat;

import com.moulberry.flashback.Flashback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.util.Mth;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

public record CinematicCameraState(boolean hideHud, boolean hideHand, float letterbox, long take, boolean passiveChat) {
    private static final CinematicCameraState OFF = new CinematicCameraState(false, false, 0f, 0, false);
    private static final boolean LOADED = FabricLoader.getInstance().isModLoaded("ji-afk-cinematic");
    private static boolean attempted;
    private static Adapter adapter;

    private record Adapter(Method activeState, Method take, Method hudSuppressed, Method handHidden, Field progress,
                           Method config, Method passiveChat) {}

    public static CinematicCameraState capture() {
        if (!LOADED) return OFF;
        try {
            if (!attempted) {
                attempted = true;
                var manager = Class.forName("com.ji.afkcinematic.cinematic.CinematicManager");
                var director = Class.forName("com.ji.afkcinematic.cinematic.CameraController");
                var hud = Class.forName("com.ji.afkcinematic.render.HUDController");
                var progress = Class.forName("com.ji.afkcinematic.render.LetterboxRenderer").getDeclaredField("progress");
                progress.setAccessible(true);
                Method config = Class.forName("com.ji.afkcinematic.config.ConfigManager").getMethod("getConfig");
                Method passiveChat = Class.forName("com.ji.afkcinematic.render.CinematicHUDManager")
                    .getMethod("shouldRenderPassiveChat", config.getReturnType());
                adapter = new Adapter(manager.getMethod("getState"), director.getMethod("getFocusTake"),
                    hud.getMethod("isSuppressed"), hud.getMethod("isHidden"), progress, config, passiveChat);
            }
            if (adapter == null) return OFF;
            boolean active = "CINEMATIC_ACTIVE".equals(((Enum<?>)adapter.activeState().invoke(null)).name());
            float progress = Mth.clamp(adapter.progress().getFloat(null), 0f, 1f);
            float inverse = 1f - progress;
            float letterbox = progress < 0.5f ? 4f * progress * progress * progress : 1f - 4f * inverse * inverse * inverse;
            boolean hideHud = (boolean)adapter.hudSuppressed().invoke(null);
            return new CinematicCameraState(hideHud, (boolean)adapter.handHidden().invoke(null), letterbox,
                active ? 1 + (long)adapter.take().invoke(null) : 0,
                hideHud && (boolean)adapter.passiveChat().invoke(null, adapter.config().invoke(null)));
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            adapter = null;
            Flashback.LOGGER.warn("Ji AFK Cinematic presentation state is unavailable. Camera transforms will still be recorded.", e);
            return OFF;
        }
    }
}
