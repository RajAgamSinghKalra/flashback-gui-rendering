package com.moulberry.flashback.mixin.visuals;

import com.moulberry.flashback.IrisShaderCompatibility;
import com.moulberry.flashback.Flashback;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.moulberry.flashback.state.EditorState;
import com.moulberry.flashback.state.EditorStateManager;
import com.moulberry.flashback.visuals.ReplayParticles;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ParticleEngine.class)
public class MixinParticleEngine {
    @Shadow private ClientLevel level;

    @WrapOperation(method = "createParticle", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/particle/ParticleEngine;add(Lnet/minecraft/client/particle/Particle;)V"))
    private void flashback$useRecordedFactorySpawns(ParticleEngine engine, Particle particle, Operation<Void> original,
            @Local(argsOnly = true) ParticleOptions options,
            @Local(argsOnly = true, ordinal = 0) double x, @Local(argsOnly = true, ordinal = 1) double y,
            @Local(argsOnly = true, ordinal = 2) double z, @Local(argsOnly = true, ordinal = 3) double vx,
            @Local(argsOnly = true, ordinal = 4) double vy, @Local(argsOnly = true, ordinal = 5) double vz) {
        var recorder = Flashback.RECORDER;
        if (recorder != null || Flashback.isInReplay()) {
            var id = BuiltInRegistries.PARTICLE_TYPE.getKey(options.getType());
            // Falling Leaves also has a path that never registers its particle types.
            if (id != null && !id.getNamespace().equals("fallingleaves")) {
                if (!ReplayParticles.shouldAdd(id, options, x, y, z, vx, vy, vz)) return;
                if (recorder != null) recorder.captureParticle(this.level, id, options, particle, x, y, z, vx, vy, vz);
            }
        }
        original.call(engine, particle);
    }

    @Inject(method = "createParticle", at = @At("HEAD"), cancellable = true)
    public void createParticle(ParticleOptions particleOptions, double d, double e, double f, double g, double h, double i, CallbackInfoReturnable<Particle> cir) {
        if (!IrisShaderCompatibility.shouldAllowVisualOverrides("particle creation filter")) {
            return;
        }
        EditorState editorState = EditorStateManager.getCurrent();
        if (editorState != null) {
            if (!editorState.replayVisuals.renderParticles) {
                cir.setReturnValue(null);
                return;
            }
            if (!editorState.filteredParticles.isEmpty()) {
                ParticleType<?> particleType = particleOptions.getType();
                Identifier resourceLocation = BuiltInRegistries.PARTICLE_TYPE.getKey(particleType);
                if (resourceLocation != null && editorState.filteredParticles.contains(resourceLocation.toString())) {
                    cir.setReturnValue(null);
                }
            }
        }
    }

    @Inject(method = "extract", at = @At("HEAD"), cancellable = true)
    public void extract(CallbackInfo ci) {
        if (!IrisShaderCompatibility.shouldAllowVisualOverrides("particle extract filter")) {
            return;
        }
        EditorState editorState = EditorStateManager.getCurrent();
        if (editorState != null && !editorState.replayVisuals.renderParticles) {
            ci.cancel();
        }
    }

}
