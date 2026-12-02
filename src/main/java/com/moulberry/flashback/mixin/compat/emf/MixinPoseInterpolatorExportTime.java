package com.moulberry.flashback.mixin.compat.emf;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.playback.ReplayServer;
import com.moulberry.flashback.visuals.CameraStateHandler;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;

@IfModLoaded("emf_compat_core")
@Pseudo
@Mixin(targets = "strm.emfcompat.core.PoseInterpolator", remap = false)
public abstract class MixinPoseInterpolatorExportTime {
    @Shadow private static float frameSeconds;
    @Shadow @Final private static Map<?, ?> STATES;
    @Unique private static ReplayServer flashback$server;
    @Unique private static int flashback$seek;
    @Unique private static float flashback$marker = Float.NaN;
    @Unique private static double flashback$time;

    @Inject(method = "beginFrame", at = @At("RETURN"), require = 0)
    private static void flashback$useExportCadence(float frameMarker, CallbackInfo ci) {
        var server = Flashback.getReplayServer();
        if (server == null) {
            if (flashback$server != null) STATES.clear();
            flashback$server = null;
            return;
        }
        double time = CameraStateHandler.currentReplaySampleTime(0);
        int seek = server.getSeekGeneration();
        if (server != flashback$server || seek != flashback$seek || time < flashback$time) {
            STATES.clear();
            frameSeconds = 0f;
        } else if (frameMarker != flashback$marker) {
            frameSeconds = (float)Math.clamp((time - flashback$time) / 20.0, 0.0, 0.1);
        } else {
            return;
        }
        flashback$server = server;
        flashback$seek = seek;
        flashback$time = time;
        flashback$marker = frameMarker;
    }
}
