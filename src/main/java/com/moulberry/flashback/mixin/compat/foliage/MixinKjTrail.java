package com.moulberry.flashback.mixin.compat.foliage;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.visuals.EnvironmentBytes;
import com.moulberry.flashback.visuals.RecordedEntityAnimation.Sample;
import com.moulberry.flashback.visuals.RecordedEntityAnimation.Track;
import com.moulberry.flashback.visuals.RecordedEnvironment;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.io.IOException;
import java.nio.ByteBuffer;

@IfModLoaded("kjgrass")
@Pseudo
@Mixin(targets = "com.khaojee05.kjgrass.TrailField", remap = false)
public class MixinKjTrail {
    @Shadow @Final private ByteBuffer pixels;
    @Shadow private int originX;
    @Shadow private int originZ;
    @Shadow private boolean originSet;
    @Shadow private boolean needsUpload;
    @Shadow private boolean cpuReady;
    @Unique private Sample flashback$trailSample;

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void flashback$restoreTrailTick(CallbackInfo ci) {
        if (flashback$restoreTrail()) ci.cancel();
    }

    @Inject(method = "tick", at = @At("RETURN"))
    private void flashback$captureTrail(CallbackInfo ci) {
        if (!this.originSet || !this.cpuReady) return;
        RecordedEnvironment.capture(Track.KJ_TRAIL, 1.8, () -> {
            var raw = ByteBuffer.allocate(this.pixels.capacity() + 8);
            raw.putInt(this.originX).putInt(this.originZ).put(this.pixels.duplicate().clear());
            try {
                return EnvironmentBytes.encode(raw.array());
            } catch (IOException error) {
                Flashback.LOGGER.warn("Could not encode foliage trail", error);
                return null;
            }
        });
    }

    @Inject(method = {"prepare", "copyPixels"}, at = @At("HEAD"))
    private void flashback$restoreTrailFrame(CallbackInfoReturnable<?> cir) {
        flashback$restoreTrail();
    }

    @Inject(method = "clear", at = @At("RETURN"))
    private void flashback$clearTrail(CallbackInfo ci) {
        this.flashback$trailSample = null;
    }

    @Unique
    private boolean flashback$restoreTrail() {
        var sample = RecordedEnvironment.sample(Track.KJ_TRAIL, 4.0);
        if (sample == null) {
            this.flashback$trailSample = null;
            return false;
        }
        if (sample == this.flashback$trailSample) return true;
        this.flashback$trailSample = sample;
        try {
            byte[] raw = EnvironmentBytes.decode(sample.values(), this.pixels.capacity() + 8);
            if (raw.length != this.pixels.capacity() + 8) return false;
            var bytes = ByteBuffer.wrap(raw);
            this.originX = bytes.getInt();
            this.originZ = bytes.getInt();
            this.pixels.duplicate().clear().put(bytes);
            this.originSet = true;
            this.needsUpload = true;
            this.cpuReady = true;
            return true;
        } catch (IOException error) {
            this.flashback$trailSample = null;
            Flashback.LOGGER.debug("Could not read foliage trail", error);
            return false;
        }
    }
}
