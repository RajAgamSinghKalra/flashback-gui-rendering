package com.moulberry.flashback.mixin.compat.particlerain;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.moulberry.flashback.compat.ReplayEnvironment;
import com.moulberry.flashback.packet.FlashbackEnvironment;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@IfModLoaded("particlerain")
@Pseudo
@Mixin(targets = "pigcart.particlerain.ParticleSpawner", remap = false)
public abstract class MixinReplayRainTimer {
    @WrapOperation(method = "tick", at = @At(value = "FIELD", opcode = Opcodes.PUTSTATIC,
        target = "Lpigcart/particlerain/ParticleSpawner;afterWeatherTicksLeft:I"))
    private static void flashback$keepRecordedWetTimer(int ticks, Operation<Void> original) {
        if (!ReplayEnvironment.active(FlashbackEnvironment.WET_WEATHER)) original.call(ticks);
    }

    @Inject(method = "onWeatherChange", at = @At("HEAD"), cancellable = true)
    private static void flashback$keepCheckpointWetTimer(CallbackInfo ci) {
        if (ReplayEnvironment.active(FlashbackEnvironment.WET_WEATHER)) ci.cancel();
    }
}
