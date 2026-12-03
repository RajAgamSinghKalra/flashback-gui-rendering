package com.moulberry.flashback.mixin.compat.menus;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.moulberry.flashback.Flashback;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@IfModLoaded("dynamic_fps")
@Pseudo
@Mixin(targets = "dynamic_fps.impl.feature.volume.SmoothVolumeHandler", remap = false)
public abstract class MixinDynamicFpsVolume {
    @ModifyExpressionValue(method = "volumeMultiplier", at = @At(value = "FIELD",
        target = "Ldynamic_fps/impl/feature/volume/SmoothVolumeHandler;active:Z"), require = 0)
    private static boolean flashback$useForegroundVolumeImmediately(boolean smoothing) {
        return smoothing && !Flashback.isExporting();
    }
}
