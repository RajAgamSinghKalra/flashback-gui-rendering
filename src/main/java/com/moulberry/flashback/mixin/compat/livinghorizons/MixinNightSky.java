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
@Mixin(targets = "dev.thekryzzz.livinghorizons.client.sky.NightSky", remap = false)
public abstract class MixinNightSky {
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true, require = 0)
    private static void flashback$useRecordedMeteors(Minecraft client, CallbackInfo ci) {
        if (ReplaySkyState.hasRecordedMeteors()) ci.cancel();
    }
}
