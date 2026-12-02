package com.moulberry.flashback.mixin.compat.maps3d;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.compat.ReplayMapVolumes;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.concurrent.ExecutorService;

@IfModLoaded("maps3d")
@Pseudo
@Mixin(targets = "com.maps3d.client.map.Map3DClientCache", remap = false)
public abstract class MixinMap3DClientCache {
    @Inject(method = "accept", at = @At("HEAD"))
    private static void flashback$rememberAcceptedVolume(int mapId, long revision, byte[] data, CallbackInfo ci) {
        ReplayMapVolumes.remember(mapId, revision, data);
    }

    @Inject(method = "clear", at = @At("HEAD"))
    private static void flashback$clearVolumeCapture(CallbackInfo ci) {
        ReplayMapVolumes.clearRecordingCache();
    }

    @Inject(method = "requestIfNeeded", at = @At("HEAD"), cancellable = true)
    private static void flashback$useRecordedVolumes(CallbackInfo ci) {
        if (Flashback.isInReplay()) ci.cancel();
    }

    @WrapOperation(method = "startBuild", at = @At(value = "INVOKE",
        target = "Ljava/util/concurrent/ExecutorService;execute(Ljava/lang/Runnable;)V"))
    private static void flashback$awaitExportMesh(ExecutorService worker, Runnable task, Operation<Void> original) {
        if (Flashback.isInReplay() && Flashback.isExporting()) task.run();
        else original.call(worker, task);
    }
}
