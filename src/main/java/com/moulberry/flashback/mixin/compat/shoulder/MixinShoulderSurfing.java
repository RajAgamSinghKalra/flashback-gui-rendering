package com.moulberry.flashback.mixin.compat.shoulder;

import com.moulberry.flashback.visuals.RecordedCameraRenderState;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@IfModLoaded("shouldersurfing")
@Pseudo
@Mixin(targets = "com.github.exopandora.shouldersurfing.client.ShoulderSurfing", remap = false)
public abstract class MixinShoulderSurfing {
    @Inject(method = "renderTick", at = @At("HEAD"), cancellable = true, require = 0)
    private void flashback$keepRecordedCrosshair(CallbackInfo ci) {
        var presentation = RecordedCameraRenderState.getPresentation();
        if (presentation != null && presentation.shoulder() != null) ci.cancel();
    }

    @Inject(method = {"isShoulderSurfing", "isTemporaryFirstPerson"}, at = @At("HEAD"), cancellable = true, require = 0)
    private void flashback$recordedViewControlsPerspective(CallbackInfoReturnable<Boolean> cir) {
        var presentation = RecordedCameraRenderState.getPresentation();
        if (presentation != null && presentation.shoulder() != null) cir.setReturnValue(false);
    }
}
