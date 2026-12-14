package com.moulberry.flashback.mixin.compat.foliage;

import com.moulberry.flashback.visuals.RecordedEntityAnimation.Track;
import com.moulberry.flashback.visuals.RecordedEnvironment;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@IfModLoaded("kjgrass")
@Pseudo
@Mixin(targets = "com.khaojee05.kjgrass.GrassManager", remap = false)
public class MixinKjWind {
    @Shadow private double windPhase;
    @Shadow private double windDt;
    @Shadow private long lastWindNanos;
    @Shadow private float windRateNow;
    @Shadow private float envStrength;
    @Shadow private float envSpeed;
    @Shadow private float wetNow;
    @Shadow private float windStrengthNow;

    @Inject(method = "updateWind", at = @At("HEAD"), cancellable = true)
    private void flashback$restoreWind(CallbackInfoReturnable<Float> cir) {
        var sample = RecordedEnvironment.sample(Track.KJ_WIND, 2.5);
        if (sample == null || sample.values().length != 7) return;
        var values = sample.values();
        this.windPhase = values[0];
        this.windDt = 0;
        this.lastWindNanos = System.nanoTime();
        this.windRateNow = values[1];
        this.envStrength = values[2];
        this.envSpeed = values[3];
        this.wetNow = values[4];
        this.windStrengthNow = values[5];
        cir.setReturnValue(values[6]);
    }

    @Inject(method = "updateWind", at = @At("RETURN"))
    private void flashback$captureWind(CallbackInfoReturnable<Float> cir) {
        RecordedEnvironment.capture(Track.KJ_WIND, 0.5, () -> new float[]{(float)this.windPhase, this.windRateNow,
            this.envStrength, this.envSpeed, this.wetNow, this.windStrengthNow, cir.getReturnValueF()});
    }
}
