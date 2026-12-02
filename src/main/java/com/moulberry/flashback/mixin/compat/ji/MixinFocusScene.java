package com.moulberry.flashback.mixin.compat.ji;

import com.moulberry.flashback.compat.CinematicFocusState;
import com.moulberry.flashback.visuals.RecordedCameraRenderState;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@IfModLoaded("ji-afk-cinematic")
@Pseudo
@Mixin(targets = "com.ji.afkcinematic.focus.FocusScene", remap = false)
public abstract class MixinFocusScene {
    @Inject(method = "current", at = @At("HEAD"), cancellable = true, require = 0)
    private static void flashback$recordedFocus(CallbackInfoReturnable<Object> cir) {
        var presentation = RecordedCameraRenderState.getPresentation();
        if (presentation == null || presentation.focus() == null) return;

        Object snapshot = CinematicFocusState.restore(presentation.focus());
        if (snapshot != null) cir.setReturnValue(snapshot);
    }
}
