package com.moulberry.flashback.mixin.compat.ji;

import com.moulberry.flashback.Flashback;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@IfModLoaded("ji-afk-cinematic")
@Pseudo
@Mixin(targets = "com.ji.afkcinematic.cinematic.CinematicManager", remap = false)
public abstract class MixinCinematicManager {
    @Inject(method = "startCinematic", at = @At("HEAD"), cancellable = true)
    private static void flashback$keepReplayCameraInControl(CallbackInfo ci) {
        if (Flashback.isInReplay()) ci.cancel();
    }
}
