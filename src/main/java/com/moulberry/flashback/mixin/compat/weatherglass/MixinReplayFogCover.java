package com.moulberry.flashback.mixin.compat.weatherglass;

import com.moulberry.flashback.compat.ReplayEnvironment;
import com.moulberry.flashback.compat.ReplayWeatherGlass;
import com.moulberry.flashback.packet.FlashbackEnvironment;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@IfModLoaded("weatherglass")
@Pseudo
@Mixin(targets = "com.duffopuffo.weatherglass.client.FogCover", remap = false)
public abstract class MixinReplayFogCover {
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private static void flashback$useRecordedCover(CallbackInfoReturnable<Boolean> cir) {
        if (ReplayEnvironment.active(FlashbackEnvironment.GLASS)) cir.setReturnValue(ReplayWeatherGlass.takeCoverRebuild());
    }
}
