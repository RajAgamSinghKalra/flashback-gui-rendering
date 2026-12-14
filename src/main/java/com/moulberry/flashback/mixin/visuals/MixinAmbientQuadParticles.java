package com.moulberry.flashback.mixin.visuals;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.moulberry.flashback.visuals.AmbientParticleFrames;
import net.minecraft.client.Camera;
import net.minecraft.client.particle.QuadParticleGroup;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(QuadParticleGroup.class)
public class MixinAmbientQuadParticles {
    @WrapOperation(method = "extractRenderState", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/particle/SingleQuadParticle;extract(Lnet/minecraft/client/renderer/state/level/QuadParticleRenderState;Lnet/minecraft/client/Camera;F)V"))
    private void flashback$captureAmbientDraw(SingleQuadParticle particle, QuadParticleRenderState state, Camera camera,
                                              float partial, Operation<Void> original) {
        if (AmbientParticleFrames.extracting()) {
            AmbientParticleFrames.extractParticle(particle, () -> original.call(particle, state, camera, partial));
        } else original.call(particle, state, camera, partial);
    }
}
