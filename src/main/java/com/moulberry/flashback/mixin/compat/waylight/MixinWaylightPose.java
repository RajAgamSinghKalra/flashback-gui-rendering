package com.moulberry.flashback.mixin.compat.waylight;

import com.moulberry.flashback.compat.ReplayWaylight;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@IfModLoaded("waylight")
@Pseudo
@Mixin(targets = "com.soradotwav.waylight.render.LanternPoseController", remap = false)
public abstract class MixinWaylightPose {
    @Inject(method = "getPoseState", at = @At("HEAD"), cancellable = true, require = 0)
    private void flashback$readRecordedSwing(CallbackInfoReturnable<Object> cir) {
        var pose = ReplayWaylight.pose();
        if (pose != null) cir.setReturnValue(pose);
    }
}
