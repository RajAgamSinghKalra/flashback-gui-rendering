package com.moulberry.flashback.mixin.compat.foliage;

import com.moulberry.flashback.compat.LivingWindReplay;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@IfModLoaded("livingwind")
@Pseudo
@Mixin(targets = "com.macatmovie.livingwind.client.ClientWindState", remap = false)
public class MixinLivingWindClock {
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private static void flashback$windTick(CallbackInfo ci) {
        if (LivingWindReplay.restore()) ci.cancel();
    }
}
