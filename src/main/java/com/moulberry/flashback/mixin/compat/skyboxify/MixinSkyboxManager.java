package com.moulberry.flashback.mixin.compat.skyboxify;

import com.moulberry.flashback.Flashback;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.lang.ref.WeakReference;
import java.util.Objects;

@IfModLoaded("skyboxify")
@Pseudo
@Mixin(targets = "btw.lowercase.skyboxify.skybox.SkyboxManager", remap = false)
public abstract class MixinSkyboxManager {
    @Shadow public abstract void tick(ClientLevel level);

    @Unique private WeakReference<ClientLevel> flashback$level = new WeakReference<>(null);
    @Unique private int flashback$tick;
    @Unique private int flashback$seek;
    @Unique private BlockPos flashback$cameraBlock;
    @Unique private boolean flashback$extracting;

    @Inject(method = "clearSkyboxes", at = @At("RETURN"))
    private void flashback$invalidateOnReload(CallbackInfo ci) {
        this.flashback$level.clear();
    }

    @Inject(method = "tick(Lnet/minecraft/client/multiplayer/ClientLevel;)V", at = @At("HEAD"), cancellable = true)
    private void flashback$skipWallClockTick(ClientLevel level, CallbackInfo ci) {
        if (!this.flashback$extracting && Flashback.getReplayServer() != null) {
            ci.cancel();
        }
    }

    @Inject(method = "isEnabled", at = @At("HEAD"))
    private void flashback$updateForReplayCamera(CallbackInfoReturnable<Boolean> cir) {
        var replay = Flashback.getReplayServer();
        var client = Minecraft.getInstance();
        if (this.flashback$extracting || replay == null || !client.isSameThread() || client.level == null
                || !replay.doClientRendering()) {
            return;
        }
        var camera = client.getCameraEntity();
        var block = camera == null ? null : camera.getOnPos();
        int tick = replay.getReplayTick();
        int seek = replay.getSeekGeneration();
        boolean cameraMovedWhilePaused = replay.replayPaused && !Flashback.isExporting()
            && !Objects.equals(block, this.flashback$cameraBlock);
        boolean levelChanged = client.level != this.flashback$level.get();
        if (!levelChanged && tick == this.flashback$tick && seek == this.flashback$seek
                && !cameraMovedWhilePaused) {
            return;
        }

        // The sky render callback checks this before choosing which layers to extract,
        // including when entering a dimension that previously had no active skies.
        this.flashback$extracting = true;
        try {
            this.tick(client.level);
        } finally {
            this.flashback$extracting = false;
        }
        if (levelChanged) {
            this.flashback$level = new WeakReference<>(client.level);
        }
        this.flashback$tick = tick;
        this.flashback$seek = seek;
        this.flashback$cameraBlock = block;
    }
}
