package com.moulberry.flashback.mixin.compat.horizon;

import com.moulberry.flashback.Flashback;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@IfModLoaded("livinghorizon")
@Pseudo
@Mixin(targets = "fr.clixmods.livinghorizon.track.SharedPositions", remap = false)
public abstract class MixinSharedPositions {
    @Shadow(remap = false) private boolean active;
    @Unique private int flashback$lastTick = Integer.MIN_VALUE;

    @Inject(method = "clear", at = @At("HEAD"))
    private void flashback$resetClock(CallbackInfo ci) {
        this.flashback$lastTick = Integer.MIN_VALUE;
    }

    @Inject(method = "update", at = @At("HEAD"), cancellable = true)
    private void flashback$ageOnReplayTicks(CallbackInfoReturnable<Boolean> cir) {
        var replay = Flashback.getReplayServer();
        if (replay == null) return;
        int tick = replay.getReplayTick();
        if (!replay.doClientRendering() || tick == this.flashback$lastTick) {
            cir.setReturnValue(this.active);
        } else {
            this.flashback$lastTick = tick;
        }
    }
}
