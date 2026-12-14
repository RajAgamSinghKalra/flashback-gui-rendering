package com.moulberry.flashback.mixin.compat.terrain;

import com.moulberry.flashback.playback.ReplayServer;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.storage.ServerLevelData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@IfModLoaded("roadweaver")
@Mixin(targets = "net.shiroha233.roadweaver.generation.InitialSpawnPlanning", remap = false)
public abstract class MixinRoadWeaverSpawnPlanning {
    @Inject(method = "beforeSpawnSearch", at = @At("HEAD"), cancellable = true)
    private static void flashback$skipInitialRoadSearch(ServerLevel level, ServerLevelData data, CallbackInfo ci) {
        if (level != null && level.getServer() instanceof ReplayServer) ci.cancel();
    }

    @Inject(method = "afterSpawnSearch", at = @At("HEAD"), cancellable = true)
    private static void flashback$skipInitialCabin(ServerLevel level, CallbackInfo ci) {
        if (level != null && level.getServer() instanceof ReplayServer) ci.cancel();
    }

    @Inject(method = "beforePrepareLevels", at = @At("HEAD"), cancellable = true)
    private static void flashback$skipInitialRoadPreparation(MinecraftServer server, CallbackInfo ci) {
        if (server instanceof ReplayServer) ci.cancel();
    }
}
