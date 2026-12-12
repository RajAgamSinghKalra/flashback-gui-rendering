package com.moulberry.flashback.mixin.compat.iris;

import com.moulberry.flashback.compat.AtlasSamplerScope;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Set;

@IfModLoaded("pagesofatlas")
@Pseudo
@Mixin(targets = "com.pagesofatlas.compat.PagesOfAtlasTextureUnits", remap = false)
public abstract class MixinPagesOfAtlasReservations {
    @Inject(method = "reserve", at = @At("HEAD"), cancellable = true, require = 0)
    private static void flashback$preserveUnrelatedTextureUnits(Set<Integer> original, CallbackInfoReturnable<Set<Integer>> cir) {
        if (AtlasSamplerScope.canSkipReservation()) {
            cir.setReturnValue(original);
        }
    }
}
