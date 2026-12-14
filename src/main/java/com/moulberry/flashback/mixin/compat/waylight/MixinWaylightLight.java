package com.moulberry.flashback.mixin.compat.waylight;

import com.moulberry.flashback.compat.ReplayWaylight;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@IfModLoaded("waylight")
@Pseudo
@Mixin(targets = "com.soradotwav.waylight.integration.LambDynamicLightsAdapter$WaylightLanternBehavior", remap = false)
public abstract class MixinWaylightLight {
    @Inject(method = "update", at = @At("RETURN"), require = 0)
    private void flashback$trackNativeLightSource(Minecraft client, CallbackInfo ci) {
        ReplayWaylight.afterLightUpdate(this);
    }
}
