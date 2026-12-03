package com.moulberry.flashback.mixin.compat.menus;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.moulberry.flashback.Flashback;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@IfModLoaded("dynamic_fps")
@Pseudo
@Mixin(targets = "dynamic_fps.impl.DynamicFPSMod", remap = false)
public abstract class MixinDynamicFpsExport {
    @ModifyExpressionValue(method = "checkForStateChanges0", at = @At(value = "INVOKE", target = "Ldynamic_fps/impl/DynamicFPSMod;isDisabled()Z"), require = 0)
    private static boolean flashback$selectFocusedSettingsForExport(boolean useFocusedSettings) {
        return useFocusedSettings || Flashback.isExporting();
    }

    @ModifyExpressionValue(method = "checkForRender()Z", at = @At(value = "INVOKE", target = "Ldynamic_fps/impl/DynamicFPSMod;checkForRender(J)Z"), require = 0)
    private static boolean flashback$allowExportDrawing(boolean shouldDraw) {
        return shouldDraw || Flashback.isExporting();
    }
}
