package com.moulberry.flashback.mixin.compat.terrain;

import com.moulberry.flashback.playback.ReplayServer;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@IfModLoaded("trmt")
@Mixin(targets = "milkucha.trmt.erosion.ErosionMapManager", remap = false)
public abstract class MixinRoadErosionReplay {
    @Inject(method = "loadState", at = @At("HEAD"), cancellable = true)
    private static void flashback$skipErosionOnReplay(ServerLevel level, CallbackInfo ci) {
        if (level.getServer() instanceof ReplayServer) ci.cancel();
    }

    @Inject(method = "onChunkLoad", at = @At("HEAD"), cancellable = true)
    private static void flashback$skipChunkErosionOnReplay(ServerLevel level, ChunkPos pos, CallbackInfo ci) {
        if (level.getServer() instanceof ReplayServer) ci.cancel();
    }
}
