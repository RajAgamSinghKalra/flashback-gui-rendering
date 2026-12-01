package com.moulberry.flashback.mixin.compat.emf;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.moulberry.flashback.Flashback;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

@IfModLoaded("entity_model_features")
@Pseudo
@Mixin(targets = "traben.entity_model_features.models.animation.math.asm.ASMAnimationHandler", remap = false)
public class MixinEmfReplayAnimation {
    @WrapOperation(method = "animateInnerNoLOD", at = @At(value = "INVOKE",
        target = "Ltraben/entity_model_features/models/animation/math/asm/ASMParser$ASMExecutor;execute([F[Z)V"),
        require = 0)
    private void flashback$keepReplayPosesFinite(@Coerce Object executor, float[] values, boolean[] flags, Operation<Void> original) {
        if (!Flashback.isInReplay()) {
            original.call(executor, values, flags);
            return;
        }
        // EMF stores these values for the next frame and uses them for part transforms.
        // A seek can give animation expressions a zero-length motion sample.
        float[] input = values.clone();
        original.call(executor, values, flags);
        for (int i = 0; i < values.length; i++) {
            if (!Float.isFinite(values[i])) {
                values[i] = Float.isFinite(input[i]) ? input[i] : 0.0f;
            }
        }
    }
}
