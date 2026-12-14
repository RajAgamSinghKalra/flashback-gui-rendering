package com.moulberry.flashback.mixin.compat.livinghorizons;

import com.moulberry.flashback.compat.ReplaySkyState;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@IfModLoaded("livinghorizons")
@Pseudo
@Mixin(targets = "dev.thekryzzz.livinghorizons.client.LivingHorizonsClient", remap = false)
public abstract class MixinAtmosphereTick {
    @Inject(method = "tick", at = @At("RETURN"), require = 0)
    private static void flashback$trackAtmosphere(Minecraft client, CallbackInfo ci) {
        ReplaySkyState.captureHorizons();
        ReplaySkyState.restoreHorizons();
    }
}
