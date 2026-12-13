package com.moulberry.flashback.mixin.compat.animation;

import com.moulberry.flashback.compat.BetterCombatReplay;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@IfModLoaded("bettercombat")
@Pseudo
@Mixin(targets = "com.zigythebird.playeranimcore.animation.AnimationController", remap = false)
public class MixinBetterCombatClock {
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true, require = 0)
    private void flashback$preventReplayTick(@Coerce Object data, CallbackInfo ci) {
        if (BetterCombatReplay.overrideTick(this)) ci.cancel();
    }

    @WrapOperation(method = "setupAnim", at = @At(value = "INVOKE",
        target = "Lcom/zigythebird/playeranimcore/animation/layered/modifier/AbstractModifier;setupAnim(Lcom/zigythebird/playeranimcore/animation/AnimationData;)V"), require = 0)
    private void flashback$useReplayPartialTick(@Coerce Object modifier, @Coerce Object data, Operation<Void> original) {
        original.call(modifier, BetterCombatReplay.withReplayFraction(this, data));
    }

    @WrapOperation(method = "process", at = @At(value = "INVOKE",
        target = "Lcom/zigythebird/playeranimcore/animation/AnimationController;processCurrentAnimation(FLcom/zigythebird/playeranimcore/animation/AnimationData;)V"),
        require = 0)
    private void flashback$useRecordedAttackPhase(@Coerce Object controller, float phase, @Coerce Object data, Operation<Void> original) {
        original.call(controller, BetterCombatReplay.animationPhase(controller, phase), data);
    }

    @Inject(method = "getAnimationTicks", at = @At("RETURN"), cancellable = true, require = 0)
    private void flashback$exposeRecordedAttackPhase(CallbackInfoReturnable<Float> cir) {
        float phase = BetterCombatReplay.replayedPhase(this, cir.getReturnValue());
        if (phase != cir.getReturnValue()) cir.setReturnValue(phase);
    }
}
