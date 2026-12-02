package com.moulberry.flashback.mixin.playback;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.ext.ReplaySpriteAnimation;
import com.moulberry.flashback.visuals.CameraStateHandler;
import com.moulberry.flashback.visuals.ReplayTextureClock;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(TextureAtlas.class)
public abstract class MixinTextureAtlasAnimation {
    @Shadow @Final private Identifier location;
    @Shadow private List<SpriteContents.AnimationState> animatedTexturesStates;
    @Shadow private void uploadAnimationFrames() {}
    @Unique private long flashback$lastReplayPhase = Long.MIN_VALUE;

    @Inject(method = "clearTextureData", at = @At("TAIL"))
    private void flashback$resetClock(CallbackInfo ci) {
        var clock = ReplayTextureClock.forAtlas(location);
        if (clock == null) return;
        flashback$lastReplayPhase = Long.MIN_VALUE;
        clock.reset();
    }

    @Inject(method = "cycleAnimationFrames", at = @At("HEAD"), cancellable = true)
    private void flashback$animateFromReplayTick(CallbackInfo ci) {
        var clock = ReplayTextureClock.forAtlas(location);
        if (clock == null) return;
        var replay = Flashback.getReplayServer();
        Long start = replay == null ? null : clock.recordedStart(replay.getMetadata());
        if (start == null) {
            clock.advance();
            if (flashback$lastReplayPhase != Long.MIN_VALUE) {
                flashback$seekAnimations(clock.liveTicks());
                flashback$lastReplayPhase = Long.MIN_VALUE;
                ci.cancel();
            }
            return;
        }
        ci.cancel();
        long phase = start + (long)Math.floor(CameraStateHandler.currentReplaySampleTime(0f));
        if (flashback$lastReplayPhase == phase) return;
        flashback$lastReplayPhase = phase;
        flashback$seekAnimations(phase);
    }

    @Unique
    private void flashback$seekAnimations(long phase) {
        if (animatedTexturesStates.isEmpty()) return;
        for (SpriteContents.AnimationState animation : animatedTexturesStates) {
            ((ReplaySpriteAnimation)(Object) animation).flashback$seek(phase);
        }
        uploadAnimationFrames();
    }
}
