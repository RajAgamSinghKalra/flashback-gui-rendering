package com.moulberry.flashback.mixin.compat.terrain;

import com.moulberry.flashback.playback.ReplayServer;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@IfModLoaded("voxyseedgen")
@Pseudo
@Mixin(targets = "mobius.voxyseedgen.chunks.RealChunks", remap = false)
abstract class MixinVoxyRealChunks {
    @Inject(method = {"serverStarted", "tick"}, at = @At("HEAD"), cancellable = true, require = 0)
    private static void flashback$preventReplayChunkGeneration(MinecraftServer server, CallbackInfo ci) {
        if (server instanceof ReplayServer) ci.cancel();
    }
}
