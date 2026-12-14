package com.moulberry.flashback.mixin.visuals;

import com.moulberry.flashback.IrisShaderCompatibility;
import com.moulberry.flashback.Flashback;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.moulberry.flashback.visuals.AmbientParticleFrames;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.state.level.ParticlesRenderState;
import com.llamalad7.mixinextras.sugar.Local;
import com.moulberry.flashback.state.EditorState;
import com.moulberry.flashback.state.EditorStateManager;
import com.moulberry.flashback.visuals.ReplayParticles;
import com.moulberry.flashback.visuals.WindParticleRandom;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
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

    @WrapMethod(method = "extract")
    private void flashback$ambientRenderStates(ParticlesRenderState state, Frustum frustum, Camera camera, float partial,
                                               Operation<Void> original) {
        var frame = AmbientParticleFrames.begin(camera);
        if (frame == null) {
            original.call(state, frustum, camera, partial);
            return;
        }
        try {
            original.call(state, frustum, camera, partial);
        } finally {
            AmbientParticleFrames.abort();
        }
        var editor = EditorStateManager.getCurrent();
        boolean render = editor == null || editor.replayVisuals.renderParticles
            || !IrisShaderCompatibility.shouldAllowVisualOverrides("particle extract filter");
        AmbientParticleFrames.finish(frame, state, render);
    }

    @WrapOperation(method = "makeParticle", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/particle/ParticleProvider;createParticle(Lnet/minecraft/core/particles/ParticleOptions;Lnet/minecraft/client/multiplayer/ClientLevel;DDDDDDLnet/minecraft/util/RandomSource;)Lnet/minecraft/client/particle/Particle;"))
    private Particle flashback$seedWindFactory(ParticleProvider<?> provider, ParticleOptions options, ClientLevel level,
                                              double x, double y, double z, double vx, double vy, double vz,
                                              RandomSource random, Operation<Particle> original) {
        if (Flashback.RECORDER == null && !Flashback.isInReplay()) {
            return original.call(provider, options, level, x, y, z, vx, vy, vz, random);
        }
        var id = BuiltInRegistries.PARTICLE_TYPE.getKey(options.getType());
        if (!WindParticleRandom.applies(id)) return original.call(provider, options, level, x, y, z, vx, vy, vz, random);
        if (!ReplayParticles.shouldAdd(id, options, x, y, z, vx, vy, vz)) return null;
        var seeded = WindParticleRandom.seeded(id, x, y, z, vx, vy, vz);
        var previous = WindParticleRandom.swap(seeded);
        try {
            return original.call(provider, options, level, x, y, z, vx, vy, vz, seeded);
        } finally {
            WindParticleRandom.swap(previous);
        }
    }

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
