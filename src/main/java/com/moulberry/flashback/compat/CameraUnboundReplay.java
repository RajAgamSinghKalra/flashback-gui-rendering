package com.moulberry.flashback.compat;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.packet.CameraPresentation.Unbound;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Method;

public final class CameraUnboundReplay {
    private static boolean available = FabricLoader.getInstance().isModLoaded("lumevale_camera");
    private static @Nullable Adapter adapter;

    private record Adapter(Object camera, Method owns, Method hideCrosshair, Method shoulder, Method opacity,
                           Method hideHands, Method setOpacity) {}

    private static Adapter getAdapter() throws ReflectiveOperationException {
        if (adapter != null) return adapter;
        Object camera = Class.forName("dev.saipzz.lumevalecamera.LumevaleCamera").getField("CAMERA").get(null);
        var type = camera.getClass();
        var state = Class.forName("dev.saipzz.lumevalecamera.ShoulderAvatarRenderState");
        adapter = new Adapter(camera, type.getMethod("ownsCamera", Minecraft.class),
            type.getMethod("hidesCrosshair", Minecraft.class), type.getMethod("handlesThirdCrosshair", Minecraft.class),
            type.getMethod("shoulderAvatarOpacity", Minecraft.class), type.getMethod("hideHands", Minecraft.class),
            state.getMethod("cameraUnbound$opacity", float.class));
        return adapter;
    }

    public record Presentation(Unbound state, boolean hideHands) {}

    public static @Nullable Presentation capture() {
        if (!available) return null;
        try {
            var a = getAdapter();
            Minecraft mc = Minecraft.getInstance();
            if (!(boolean)a.owns.invoke(a.camera, mc)) return null;
            // Custom shoulder reticles are part of the recorded HUD. The
            // fallback HUD must not add a centered vanilla reticle over them.
            boolean hideCrosshair = (boolean)a.hideCrosshair.invoke(a.camera, mc) || (boolean)a.shoulder.invoke(a.camera, mc);
            float opacity = (float)a.opacity.invoke(a.camera, mc);
            return new Presentation(new Unbound(hideCrosshair, Float.isFinite(opacity) ? Mth.clamp(opacity, 0f, 1f) : 1f),
                (boolean)a.hideHands.invoke(a.camera, mc));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            disable(e);
            return null;
        }
    }

    public static void restoreOpacity(AvatarRenderState avatar, Unbound state) {
        if (!available) return;
        try {
            var method = getAdapter().setOpacity;
            if (method.getDeclaringClass().isInstance(avatar)) method.invoke(avatar, state.avatarOpacity());
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            disable(e);
        }
    }

    private static void disable(Throwable error) {
        available = false;
        Flashback.LOGGER.warn("Camera Unbound recorded presentation unavailable", error);
    }
}
