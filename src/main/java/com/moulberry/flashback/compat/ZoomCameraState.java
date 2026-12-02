package com.moulberry.flashback.compat;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.packet.CameraPresentation.Zoom;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

public final class ZoomCameraState {
    private static final String PACKAGE = "page.langeweile.ok_zoomer.";
    private static final boolean LOADED = FabricLoader.getInstance().isModLoaded("ok_zoomer");
    private static final Zoom OFF = new Zoom(0, null, 0f, 1f, 1f);
    private static boolean attempted;
    private static @Nullable Adapter adapter;

    private record Adapter(Method core, Method transition, Method overlay, Method transitionActive, Method apply,
                           Method fade, Method overlayActive, Object scaleOption, Object fadeOption, Method optionValue,
                           Class<?> spyglass, Field glassTexture, Field glassScale, Class<?> vignette, Field vignetteTexture) {}

    public static @Nullable Zoom capture(float partialTick) {
        if (!LOADED) return null;
        try {
            if (!attempted) {
                attempted = true;
                var zoom = Class.forName(PACKAGE + "zoom.Zoom");
                var core = Class.forName(PACKAGE + "zoom.ZoomCore");
                var transition = Class.forName(PACKAGE + "zoom.transitions.EasedTransitionMode");
                var overlay = Class.forName(PACKAGE + "zoom.overlays.Overlay");
                var spyglass = Class.forName(PACKAGE + "zoom.overlays.SpyglassOverlay");
                var vignette = Class.forName(PACKAGE + "zoom.overlays.VignetteOverlay");
                Object config = Class.forName(PACKAGE + "config.OkZoomerConfigManager").getField("CONFIG").get(null);
                Object appearance = config.getClass().getField("appearance").get(config);
                Object scaleOption = appearance.getClass().getField("persistentInterface").get(appearance);
                Object fadeOption = appearance.getClass().getField("hideCrosshair").get(appearance);
                adapter = new Adapter(zoom.getMethod("getZoomCore"), core.getMethod("transitionMode"), core.getMethod("overlay"),
                    transition.getMethod("getActive"), transition.getMethod("applyZoom", float.class, float.class),
                    transition.getMethod("getFade", float.class), overlay.getMethod("getActive"),
                    scaleOption, fadeOption, scaleOption.getClass().getMethod("value"), spyglass, field(spyglass, "textureId"),
                    field(spyglass, "scale"), vignette, field(vignette, "textureId"));
            }
            var a = adapter;
            if (a == null) return null;
            Object core = a.core.invoke(null);
            Object transition = a.transition.invoke(core);
            if (!(boolean)a.transitionActive.invoke(transition)) return OFF;
            float fade = Mth.clamp((float)a.fade.invoke(transition, partialTick), 0f, 1f);
            boolean keepHud = (boolean)a.optionValue.invoke(a.scaleOption);
            boolean fadeCrosshair = (boolean)a.optionValue.invoke(a.fadeOption);
            float scale = keepHud ? 1f : 1f / (float)a.apply.invoke(transition, 1f, partialTick);
            float crosshairAlpha = fadeCrosshair ? 1f - fade : 1f;
            Object overlay = a.overlay.invoke(core);
            if (overlay != null && (boolean)a.overlayActive.invoke(overlay)) {
                if (a.spyglass.isInstance(overlay)) {
                    return new Zoom(Zoom.SPYGLASS, (Identifier)a.glassTexture.get(overlay), a.glassScale.getFloat(overlay), scale, crosshairAlpha);
                }
                if (a.vignette.isInstance(overlay)) {
                    return new Zoom(Zoom.VIGNETTE, (Identifier)a.vignetteTexture.get(overlay), fade, scale, crosshairAlpha);
                }
            }
            return new Zoom(0, null, 0f, scale, crosshairAlpha);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            adapter = null;
            Flashback.LOGGER.warn("Ok Zoomer presentation capture is unavailable", e);
            return null;
        }
    }

    private static Field field(Class<?> type, String name) throws NoSuchFieldException {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }
}
