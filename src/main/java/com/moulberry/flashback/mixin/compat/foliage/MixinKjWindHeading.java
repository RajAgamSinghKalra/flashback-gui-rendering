package com.moulberry.flashback.mixin.compat.foliage;

import com.moulberry.flashback.visuals.RecordedEntityAnimation.Track;
import com.moulberry.flashback.visuals.RecordedEnvironment;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@IfModLoaded("kjgrass")
@Pseudo
@Mixin(targets = "com.khaojee05.kjgrass.WindfallBridge", remap = false)
public class MixinKjWindHeading {
    @Inject(method = "headingDeg", at = @At("RETURN"), cancellable = true)
    private static void flashback$recordedHeading(CallbackInfoReturnable<Double> cir) {
        if (!RecordedEnvironment.active() || !Minecraft.getInstance().isSameThread()) return;
        var sample = RecordedEnvironment.sample(Track.KJ_WIND_HEADING, 2.5);
        if (sample != null && sample.values().length == 1) {
            cir.setReturnValue((double)sample.values()[0]);
        } else {
            RecordedEnvironment.capture(Track.KJ_WIND_HEADING, 0.7, () -> new float[]{(float)cir.getReturnValueD()});
        }
    }
}
