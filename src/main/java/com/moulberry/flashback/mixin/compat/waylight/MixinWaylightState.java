package com.moulberry.flashback.mixin.compat.waylight;

import com.moulberry.flashback.compat.ReplayWaylight;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@IfModLoaded("waylight")
@Pseudo
@Mixin(targets = "com.soradotwav.waylight.lantern.VirtualLanternController", remap = false)
public abstract class MixinWaylightState {
    @Inject(method = {"tick", "toggle"}, at = @At("HEAD"), cancellable = true, require = 0)
    private void flashback$keepRecordedLantern(Minecraft client, CallbackInfo ci) {
        if (ReplayWaylight.active()) ci.cancel();
    }

    @Inject(method = "getState", at = @At("HEAD"), cancellable = true, require = 0)
    private void flashback$readRecordedLantern(CallbackInfoReturnable<Object> cir) {
        var state = ReplayWaylight.state();
        if (state != null) cir.setReturnValue(state);
    }
}
