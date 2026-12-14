package com.moulberry.flashback.mixin.compat.terrain;

import com.moulberry.flashback.playback.ReplayServer;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@IfModLoaded("roadweaver")
@Mixin(targets = "net.shiroha233.roadweaver.planning.fabric.ServerPlanningHooks", remap = false)
public abstract class MixinRoadWeaverReplay {
    @Inject(method = {"lambda$register$0", "lambda$register$1", "lambda$register$3", "lambda$register$4"},
        at = @At("HEAD"), cancellable = true)
    private static void flashback$skipPlanningOnReplay(MinecraftServer server, CallbackInfo ci) {
        if (server instanceof ReplayServer) ci.cancel();
    }

    @Inject(method = "lambda$register$2", at = @At("HEAD"), cancellable = true)
    private static void flashback$skipSignGenerationOnReplay(ServerLevel level, LevelChunk chunk, boolean generated, CallbackInfo ci) {
        if (level.getServer() instanceof ReplayServer) ci.cancel();
    }

    @Inject(method = "lambda$register$5", at = @At("HEAD"), cancellable = true)
    private static void flashback$skipReplayCacheUnload(MinecraftServer server, ServerLevel level, CallbackInfo ci) {
        if (server instanceof ReplayServer) ci.cancel();
    }
}
