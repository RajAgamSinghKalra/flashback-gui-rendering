package com.moulberry.flashback.mixin.compat.horizon;

import com.moulberry.flashback.playback.ReplayServer;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@IfModLoaded("livinghorizon")
@Pseudo
@Mixin(targets = "fr.clixmods.livinghorizon.track.PositionPublisher", remap = false)
public abstract class MixinPositionPublisher {
    @Shadow(remap = false) @Final private MinecraftServer server;

    @Inject(method = "run", at = @At("HEAD"), cancellable = true)
    private void flashback$replayUsesRecordedReports(CallbackInfo ci) {
        if (this.server instanceof ReplayServer) ci.cancel();
    }
}
