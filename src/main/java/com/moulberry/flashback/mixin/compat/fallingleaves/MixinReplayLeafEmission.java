package com.moulberry.flashback.mixin.compat.fallingleaves;

import com.moulberry.flashback.compat.ReplayFallingLeaves;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.util.RandomSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@IfModLoaded("fallingleaves")
@Pseudo
@Mixin(targets = "randommcsomethin.fallingleaves.util.LeafUtil", remap = false)
public abstract class MixinReplayLeafEmission {
    @Inject(method = "spawnParticle", at = @At("HEAD"), cancellable = true)
    private static void flashback$recordLeafAtSource(BlockParticleOption options, double x, double y, double z,
                                                   RandomSource random, CallbackInfo ci) {
        if (!ReplayFallingLeaves.allowLocalEmission()) ci.cancel();
        else ReplayFallingLeaves.record(options, x, y, z);
    }
}
