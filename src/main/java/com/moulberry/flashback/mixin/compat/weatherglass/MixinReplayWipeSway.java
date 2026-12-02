package com.moulberry.flashback.mixin.compat.weatherglass;

import com.moulberry.flashback.compat.ReplayEnvironment;
import com.moulberry.flashback.packet.FlashbackEnvironment;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@IfModLoaded("weatherglass")
@Pseudo
@Mixin(targets = "com.duffopuffo.weatherglass.client.WipeSway", remap = false)
public abstract class MixinReplayWipeSway {
    @Inject(method = "advance", at = @At("HEAD"), cancellable = true)
    private static void flashback$useRecordedArmSway(CallbackInfo ci) {
        if (ReplayEnvironment.active(FlashbackEnvironment.GLASS)) ci.cancel();
    }
}
