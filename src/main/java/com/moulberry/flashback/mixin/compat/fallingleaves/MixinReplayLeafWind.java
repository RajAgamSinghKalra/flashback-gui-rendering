package com.moulberry.flashback.mixin.compat.fallingleaves;

import com.moulberry.flashback.compat.ReplayEnvironment;
import com.moulberry.flashback.packet.FlashbackEnvironment;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@IfModLoaded("fallingleaves")
@Pseudo
@Mixin(targets = "randommcsomethin.fallingleaves.util.Wind", remap = false)
public abstract class MixinReplayLeafWind {
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private static void flashback$useRecordedWind(CallbackInfo ci) {
        if (ReplayEnvironment.active(FlashbackEnvironment.LEAF_WIND)) ci.cancel();
    }
}
