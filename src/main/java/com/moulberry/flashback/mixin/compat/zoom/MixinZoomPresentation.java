package com.moulberry.flashback.mixin.compat.zoom;

import com.moulberry.flashback.visuals.RecordedCameraRenderState;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@IfModLoaded("ok_zoomer")
@Pseudo
@Mixin(targets = {"page.langeweile.ok_zoomer.zoom.transitions.EasedTransitionMode",
    "page.langeweile.ok_zoomer.zoom.overlays.VignetteOverlay", "page.langeweile.ok_zoomer.zoom.overlays.SpyglassOverlay"},
    remap = false)
public abstract class MixinZoomPresentation {
    @Inject(method = "getActive", at = @At("HEAD"), cancellable = true, require = 0)
    private void flashback$skipLiveOverlay(CallbackInfoReturnable<Boolean> cir) {
        var presentation = RecordedCameraRenderState.getPresentation();
        if (presentation != null && presentation.zoom() != null) cir.setReturnValue(false);
    }

    @Inject(method = "getFade", at = @At("HEAD"), cancellable = true, require = 0)
    private void flashback$avoidDoubleCrosshairFade(float partialTick, CallbackInfoReturnable<Float> cir) {
        var presentation = RecordedCameraRenderState.getPresentation();
        if (presentation != null && presentation.zoom() != null) cir.setReturnValue(0f);
    }
}
