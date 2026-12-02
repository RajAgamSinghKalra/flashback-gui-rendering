package com.moulberry.flashback.mixin.compat.emf;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.playback.ReplayServer;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@IfModLoaded("touch_n_motion")
@Pseudo
@Mixin(targets = "strm.touchnmotion.net.ClientHands", remap = false)
public abstract class MixinTouchMotionHands {
    @Shadow public static void forgetAll() { throw new AssertionError(); }
    @Unique private static ReplayServer flashback$server;
    @Unique private static int flashback$seek;

    @Inject(method = {"tick()V", "receive(Lstrm/touchnmotion/net/HandsState;)V",
        "receive(Lstrm/touchnmotion/net/HandsAct;)V", "receive(Lstrm/touchnmotion/net/HandsWork;)V"},
        at = @At("HEAD"), require = 0)
    private static void flashback$dropContactsOnJump(CallbackInfo ci) {
        var server = Flashback.getReplayServer();
        if (server != flashback$server || (server != null && server.getSeekGeneration() != flashback$seek)) {
            forgetAll();
            flashback$server = server;
            flashback$seek = server == null ? 0 : server.getSeekGeneration();
        }
    }
}
