package com.moulberry.flashback.mixin.compat.asyncparticles;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.moulberry.flashback.compat.ReplayParticleTicks;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.ParticleEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@IfModLoaded("asyncparticles")
@Pseudo
@Mixin(targets = "fun.qu_an.minecraft.asyncparticles.client.core.particle.tick.AsyncTickBehavior", remap = false)
public abstract class MixinReplayAsyncParticleTick {
    @WrapWithCondition(method = "postTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/particle/ParticleEngine;tick()V"))
    private boolean flashback$followTheWorldClock(ParticleEngine particles) {
        return ReplayParticleTicks.allowAsyncTick(Minecraft.getInstance());
    }
}
