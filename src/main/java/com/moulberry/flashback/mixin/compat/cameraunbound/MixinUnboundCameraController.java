package com.moulberry.flashback.mixin.compat.cameraunbound;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.compat.FlashbackMixinPlugin;
import com.moulberry.flashback.compat.SharedCameraCrosshair;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.Inject;

@IfModLoaded("lumevale_camera")
@Pseudo
@Mixin(targets = "dev.saipzz.lumevalecamera.CameraController", remap = false)
public abstract class MixinUnboundCameraController {
    @Inject(method = "active", at = @At("HEAD"), cancellable = true, require = 0)
    private void flashback$useReplayCameraController(Minecraft minecraft, CallbackInfoReturnable<Boolean> cir) {
        if (Flashback.isInReplay() || FlashbackMixinPlugin.usesSharedCrosshair() && SharedCameraCrosshair.shoulderActive()) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = {"apply", "finishSpatialPose"}, at = @At("HEAD"), cancellable = true, require = 0)
    private void flashback$keepReplayCameraPose(CallbackInfo ci) {
        if (Flashback.isInReplay()) ci.cancel();
    }

    @Inject(method = "spatialFov", at = @At("HEAD"), cancellable = true, require = 0)
    private void flashback$keepReplayFov(float fov, CallbackInfoReturnable<Float> cir) {
        if (Flashback.isInReplay()) cir.setReturnValue(fov);
    }
}
