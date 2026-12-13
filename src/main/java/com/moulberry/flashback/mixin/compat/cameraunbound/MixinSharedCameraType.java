package com.moulberry.flashback.mixin.compat.cameraunbound;

import com.moulberry.flashback.compat.SharedCameraCrosshair;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.minecraft.client.CameraType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@IfModLoaded("lumevale_camera")
@Mixin(CameraType.class)
public abstract class MixinSharedCameraType {
    @Inject(method = "isFirstPerson", at = @At("HEAD"), cancellable = true)
    private void flashback$sharedCrosshairVisibility(CallbackInfoReturnable<Boolean> cir) {
        var visible = SharedCameraCrosshair.visibility((CameraType)(Object)this);
        if (visible != null) cir.setReturnValue(visible);
    }
}
