package com.moulberry.flashback.mixin.visuals;

import com.moulberry.flashback.Flashback;
import net.minecraft.client.particle.Particle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Particle.class)
public abstract class MixinParticle {
    @Inject(method = "scale", at = @At("RETURN"))
    private void flashback$recordCascadeSize(float multiplier, CallbackInfoReturnable<Particle> cir) {
        var recorder = Flashback.RECORDER;
        if (recorder != null && getClass().getName().equals("com.leclowndu93150.particular.particles.CascadeParticle")) {
            recorder.scaleCapturedParticle((Particle)(Object)this, multiplier);
        }
    }

    @Inject(method = "setParticleSpeed", at = @At("RETURN"))
    private void flashback$recordCascadeSpeed(double x, double y, double z, CallbackInfo ci) {
        var recorder = Flashback.RECORDER;
        if (recorder != null && getClass().getName().equals("com.leclowndu93150.particular.particles.CascadeParticle")) {
            recorder.setCapturedParticleSpeed((Particle)(Object)this, x, y, z);
        }
    }
}
