package com.moulberry.flashback.mixin.compat.waveycapes;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.compat.WaveyCapeClock;
import com.moulberry.flashback.playback.ReplayServer;
import com.moulberry.flashback.visuals.CameraStateHandler;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Keep WaveyCapes wind tied to replay time, including seeks and export warmup. */
@IfModLoaded("waveycapes")
@Pseudo
@Mixin(targets = "dev.tr7zw.waveycapes.render.CustomCapeRenderer", remap = false)
public abstract class MixinWaveyCapeWindClock {
    @WrapOperation(method = "getNatrualWindSwing", at = @At(value = "INVOKE", target = "Ljava/lang/System;currentTimeMillis()J"), require = 0, remap = false)
    private long flashback$replayWindClock(Operation<Long> original) {
        ReplayServer server = Flashback.getReplayServer();
        if (!Flashback.isInReplay() || server == null) return original.call();
        Integer phase = server.getMetadata().waveyCapeWindPhase;
        return WaveyCapeClock.replayMillis(phase == null ? 0 : phase,
            CameraStateHandler.currentReplaySampleTime(0.0f));
    }
}
