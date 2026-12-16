package com.moulberry.flashback.mixin.audio;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.playback.ReplayServer;
import com.moulberry.flashback.sound.FlashbackAudioBuffer;
import com.moulberry.flashback.sound.FlashbackAudioManager;
import com.moulberry.flashback.sound.ReplaySoundscape;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.ChannelAccess;
import net.minecraft.client.sounds.SoundEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SoundEngine.class)
public class MixinSoundEngine {
    @Shadow @Final private java.util.Map<SoundInstance, ChannelAccess.ChannelHandle> instanceToChannel;

    @Unique
    private boolean wasExportingAudio = false;

    @Inject(method = "destroy", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/audio/Library;cleanup()V"))
    public void destroy(CallbackInfo ci) {
        FlashbackAudioManager.invalidateLoadedBuffers();
        com.moulberry.flashback.compat.ReplayVillagerNews.audioDeviceReloaded();
        ReplaySoundscape.stop(Minecraft.getInstance());
    }

    @Inject(method = "shouldChangeDevice", at = @At("HEAD"), cancellable = true)
    public void shouldChangeDevice(CallbackInfoReturnable<Boolean> cir) {
        boolean isExportingAudio = Flashback.isExporting() && Flashback.EXPORT_JOB.getSettings().recordAudio();

        if (wasExportingAudio != isExportingAudio) {
            wasExportingAudio = isExportingAudio;
            cir.setReturnValue(true);
        } else if (isExportingAudio) {
            cir.setReturnValue(false);
        }
    }

    @com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "play",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/sounds/SoundBufferLibrary;getStream(Lnet/minecraft/resources/Identifier;Z)Ljava/util/concurrent/CompletableFuture;"))
    private java.util.concurrent.CompletableFuture<net.minecraft.client.sounds.AudioStream> flashback$seekDialogueStream(
        net.minecraft.client.sounds.SoundBufferLibrary library, net.minecraft.resources.Identifier id, boolean loop,
        com.llamalad7.mixinextras.injector.wrapoperation.Operation<java.util.concurrent.CompletableFuture<net.minecraft.client.sounds.AudioStream>> original) {
        return com.moulberry.flashback.compat.ReplayVillagerNews.seekStream(original.call(library, id, loop));
    }

    @Inject(method = "play", at = @At("HEAD"), cancellable = true)
    public void play(SoundInstance soundInstance, CallbackInfoReturnable<SoundEngine.PlayResult> cir) {
        if (ReplaySoundscape.replaces(soundInstance)) {
            cir.setReturnValue(SoundEngine.PlayResult.NOT_STARTED);
            return;
        }
        ReplayServer replayServer = Flashback.getReplayServer();
        if (replayServer != null && Flashback.EXPORT_JOB == null && replayServer.replayPaused) {
            cir.setReturnValue(SoundEngine.PlayResult.NOT_STARTED);
        }
    }

    @Inject(method = "play", at = @At("RETURN"))
    private void flashback$captureClientSound(SoundInstance sound, CallbackInfoReturnable<SoundEngine.PlayResult> cir) {
        var recorder = Flashback.RECORDER;
        if (recorder != null && cir.getReturnValue() == SoundEngine.PlayResult.STARTED) {
            recorder.captureClientSound(sound);
        }
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void flashback$observeAmbience(boolean paused, CallbackInfo ci) {
        var recorder = Flashback.RECORDER;
        if (recorder != null) recorder.observeAmbience(this.instanceToChannel.keySet());
        if (Flashback.isInReplay()) ReplaySoundscape.tick(Minecraft.getInstance());
    }

}
