package com.moulberry.flashback.mixin.compat.skyboxify;

import com.moulberry.flashback.Flashback;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.ref.WeakReference;

@IfModLoaded("skyboxify")
@Pseudo
@Mixin(targets = "btw.lowercase.skyboxify.skybox.impl.SkyLayer", remap = false)
public abstract class MixinSkyLayer {
    @Shadow private float alpha;

    @Unique private WeakReference<ClientLevel> flashback$level;
    @Unique private int flashback$seek;
    @Unique private int flashback$tick;

    @Inject(method = "tick", at = @At("HEAD"))
    private void flashback$forgetFadeAfterSeek(CallbackInfo ci) {
        var replay = Flashback.getReplayServer();
        var level = Minecraft.getInstance().level;
        if (replay == null) {
            if (this.flashback$level != null) {
                this.alpha = -1.0f;
                this.flashback$level = null;
            }
            return;
        }
        int seek = replay.getSeekGeneration();
        int tick = replay.getReplayTick();
        boolean levelChanged = this.flashback$level == null || this.flashback$level.get() != level;
        if (levelChanged || seek != this.flashback$seek || tick < this.flashback$tick
                || (tick == this.flashback$tick && !Flashback.isExporting() && replay.replayPaused)) {
            // Skyboxify uses this sentinel to evaluate biome/height without the old fade.
            this.alpha = -1.0f;
        }
        this.flashback$seek = seek;
        this.flashback$tick = tick;
        if (levelChanged) {
            this.flashback$level = new WeakReference<>(level);
        }
    }
}
