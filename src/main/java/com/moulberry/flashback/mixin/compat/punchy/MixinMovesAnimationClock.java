package com.moulberry.flashback.mixin.compat.punchy;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.playback.ReplayServer;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@IfModLoaded("punchy_moves")
@Pseudo
@Mixin(targets = "punchymoves.client.render.AnimationRenderClock", remap = false)
public abstract class MixinMovesAnimationClock {
    @Shadow private boolean rewound;
    @Unique private ReplayServer flashback$server;
    @Unique private int flashback$seek;

    @Inject(method = "consumeRewind", at = @At("HEAD"), require = 0)
    private void flashback$invalidateOnTimelineJump(CallbackInfoReturnable<Boolean> ci) {
        var server = Flashback.getReplayServer();
        if (server != null && (server != flashback$server || server.getSeekGeneration() != flashback$seek)) {
            if (flashback$server != null || server.getSeekGeneration() != 0) rewound = true;
            flashback$seek = server.getSeekGeneration();
        }
        flashback$server = server;
    }
}
