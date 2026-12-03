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
                           Method fade, Method overlayActive, Object scaleOption, Object fadeOption, Object handsOption, Method optionValue,
                           Class<?> spyglass, Field glassTexture, Field glassScale, Class<?> vignette, Field vignetteTexture) {}

    public static @Nullable Zoom capture(float partialTick) {
        var a = getAdapter();
        if (a == null) return null;
        try {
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

    public static float applyLivePreviewZoom(float base, float partialTick, boolean hands) {
        if (!Flashback.isInReplay() || Flashback.isExporting()) return base;
        var a = getAdapter();
        if (a == null) return base;
        try {
            Object transition = a.transition.invoke(a.core.invoke(null));
            if (!(boolean) a.transitionActive.invoke(transition) || hands && !(boolean) a.optionValue.invoke(a.handsOption)) return base;
            float zoomed = (float) a.apply.invoke(transition, base, partialTick);
            return Float.isFinite(zoomed) && zoomed > 0f ? zoomed : base;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException ex) {
            adapter = null;
            Flashback.LOGGER.warn("Ok Zoomer live replay zoom is unavailable", ex);
            return base;
        }
    }

    private static @Nullable Adapter getAdapter() {
        if (!LOADED || attempted) return adapter;
        attempted = true;
        try {
            var zoom = Class.forName(PACKAGE + "zoom.Zoom");
            var core = Class.forName(PACKAGE + "zoom.ZoomCore");
            Method transitionMode = core.getMethod("transitionMode");
            var transition = transitionMode.getReturnType();
            var overlay = Class.forName(PACKAGE + "zoom.overlays.Overlay");
            var spyglass = Class.forName(PACKAGE + "zoom.overlays.SpyglassOverlay");
            var vignette = Class.forName(PACKAGE + "zoom.overlays.VignetteOverlay");
            Object config = Class.forName(PACKAGE + "config.OkZoomerConfigManager").getField("CONFIG").get(null);
            Object appearance = config.getClass().getField("appearance").get(config);
            Object scaleOption = appearance.getClass().getField("persistentInterface").get(appearance);
            Object fadeOption = appearance.getClass().getField("hideCrosshair").get(appearance);
            Object handsOption = appearance.getClass().getField("zoomHands").get(appearance);
            adapter = new Adapter(zoom.getMethod("getZoomCore"), transitionMode, core.getMethod("overlay"),
                transition.getMethod("getActive"), transition.getMethod("applyZoom", float.class, float.class),
                transition.getMethod("getFade", float.class), overlay.getMethod("getActive"),
                scaleOption, fadeOption, handsOption, scaleOption.getClass().getMethod("value"), spyglass, field(spyglass, "textureId"),
                field(spyglass, "scale"), vignette, field(vignette, "textureId"));
        } catch (ReflectiveOperationException | LinkageError | RuntimeException ex) {
            Flashback.LOGGER.warn("Could not bind Ok Zoomer's replay camera integration", ex);
        }
        return adapter;
    }

    private static Field field(Class<?> type, String name) throws NoSuchFieldException {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }
}
