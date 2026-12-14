package com.moulberry.flashback.mixin.compat.foliage;

import com.moulberry.flashback.compat.Mc2FoliageLighting;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@IfModLoaded("mc2_interactivefoliage")
@Pseudo
@Mixin(targets = "net.karto.mc2.mc2_interactivefoliage.gpu.GpuFoliageRenderer", remap = false)
public class MixinMc2FoliageLighting {
    @Inject(method = "putSection", at = @At("HEAD"))
    private static void flashback$restoreSectionLight(long key, @Coerce Object section, CallbackInfo ci) {
        Mc2FoliageLighting.restoreSection(key, section);
    }
}
