package com.moulberry.flashback.mixin.compat.particlerain;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.compat.ReplayParticleTicks;
import com.moulberry.flashback.visuals.CameraStateHandler;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@IfModLoaded("particlerain")
@Pseudo
@Mixin(targets = "pigcart.particlerain.ParticleRain", remap = false)
public abstract class MixinReplayRainSpawner {
    @Inject(method = "onTick", at = @At("HEAD"), cancellable = true, require = 0)
    private static void flashback$pauseRainWithReplay(Minecraft client, CallbackInfo ci) {
        if (!ReplayParticleTicks.allowAsyncTick(client)) ci.cancel();
    }

    @WrapOperation(method = "onTick", at = @At(value = "INVOKE",
        target = "Lpigcart/particlerain/ParticleSpawner;tick(Lnet/minecraft/client/multiplayer/ClientLevel;Lnet/minecraft/world/phys/Vec3;)V"), require = 0)
    private static void flashback$spawnRainAroundTheReplayedView(ClientLevel level, Vec3 camera, Operation<Void> original) {
        if (Flashback.isInReplay()) {
            var sample = CameraStateHandler.getRecordedWeatherCamera();
            if (sample != null) camera = new Vec3(sample.x(), sample.y(), sample.z());
        }
        original.call(level, camera);
    }
}
