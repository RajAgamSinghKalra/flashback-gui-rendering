package com.moulberry.flashback.mixin.compat.ji;

import com.moulberry.flashback.compat.CinematicMusicState;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@IfModLoaded("ji-afk-cinematic")
@Pseudo
@Mixin(targets = "com.ji.afkcinematic.music.CinematicMusicInstance", remap = false)
public abstract class MixinCinematicMusicInstance implements CinematicMusicState.Clock {
    @Unique private int flashback$musicTicks;

    @Inject(method = "tick", at = @At("TAIL"), require = 0)
    private void flashback$advanceMusic(CallbackInfo ci) {
        this.flashback$musicTicks++;
    }

    @Override
    public int flashback$getMusicTicks() {
        return this.flashback$musicTicks;
    }
}
