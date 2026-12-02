package com.moulberry.flashback.mixin.compat.emf;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.playback.ReplayServer;
import com.moulberry.flashback.visuals.CameraStateHandler;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@IfModLoaded("touch_n_motion")
@Pseudo
@Mixin(targets = "strm.touchnmotion.interaction.FrameClock", remap = false)
public abstract class MixinTouchMotionFrameClock {
    @Shadow public abstract void reset();
    @Unique private ReplayServer flashback$server;
    @Unique private int flashback$seek;

    @WrapMethod(method = "tick(FJ)D", require = 0)
    private double flashback$advanceWithReplay(float marker, long wallTime, Operation<Double> original) {
        var server = Flashback.getReplayServer();
        if (server != flashback$server || (server != null && server.getSeekGeneration() != flashback$seek)) {
            reset();
            flashback$server = server;
            flashback$seek = server == null ? 0 : server.getSeekGeneration();
        }
        long time = server == null ? wallTime : 1L + Math.round(CameraStateHandler.currentReplaySampleTime(0) * 50_000_000D);
        return original.call(marker, time);
    }
}
