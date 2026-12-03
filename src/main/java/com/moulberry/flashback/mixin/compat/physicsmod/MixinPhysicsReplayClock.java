package com.moulberry.flashback.mixin.compat.physicsmod;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.compat.ReplayPhysics;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@IfModLoaded("physicsmod")
@Pseudo
@Mixin(targets = "net.diebuddies.compat.Flashback", remap = false)
public abstract class MixinPhysicsReplayClock {
    @Inject(method = "getReplayTick", at = @At("HEAD"), cancellable = true, require = 0)
    private static void flashback$preciseTick(CallbackInfoReturnable<Double> cir) {
        var replay = Flashback.getReplayServer();
        if (replay != null) cir.setReturnValue(ReplayPhysics.currentTick(replay));
    }

    @Inject(method = "calculatePlaybackSpeed", at = @At("HEAD"), cancellable = true, require = 0)
    private static void flashback$beginPhysicsFrame(CallbackInfo ci) {
        var replay = Flashback.getReplayServer();
        if (replay != null) {
            ReplayPhysics.beginFrame(replay);
            ci.cancel();
        }
    }

    @Inject(method = "getPlaybackSpeed", at = @At("HEAD"), cancellable = true, require = 0)
    private static void flashback$physicsFrameSeconds(double fallback, CallbackInfoReturnable<Double> cir) {
        if (Flashback.isInReplay()) cir.setReturnValue(ReplayPhysics.frameSeconds());
    }
}
