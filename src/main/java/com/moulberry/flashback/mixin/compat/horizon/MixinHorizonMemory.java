package com.moulberry.flashback.mixin.compat.horizon;

import com.moulberry.flashback.Flashback;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@IfModLoaded("livinghorizon")
@Pseudo
@Mixin(targets = {"fr.clixmods.livinghorizon.track.RestingPlayers", "fr.clixmods.livinghorizon.track.MobMemory",
    "fr.clixmods.livinghorizon.ambient.EggCalendar"}, remap = false)
public abstract class MixinHorizonMemory {
    @Shadow(remap = false) abstract void close();

    @Inject(method = "open", at = @At("HEAD"), cancellable = true)
    private void flashback$keepReplayMemoryInSession(String world, CallbackInfo ci) {
        if (Flashback.isInReplay()) {
            this.close();
            ci.cancel();
        }
    }
}
