package com.moulberry.flashback.mixin.compat.emf;

import com.moulberry.flashback.Flashback;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@IfModLoaded("entity_model_features")
@Pseudo
@Mixin(targets = "traben.entity_model_features.models.animation.state.EMFState", remap = false)
public class MixinEmfExportFrame {
    @Inject(method = "getFrameCounter", at = @At("HEAD"), cancellable = true, require = 0)
    private static void flashback$useExportFrame(CallbackInfoReturnable<Float> ci) {
        if (Flashback.isExporting() && Flashback.EXPORT_JOB.getEntityAnimationFrame() >= 0) {
            ci.setReturnValue(8.0f + Flashback.EXPORT_JOB.getEntityAnimationFrame());
        }
    }
}
