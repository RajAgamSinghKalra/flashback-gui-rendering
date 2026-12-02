package com.moulberry.flashback.mixin.record;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.compat.ReplayEnvironment;
import com.moulberry.flashback.packet.FlashbackEnvironment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ClientLevel.class)
public abstract class MixinEnvironmentSound {
    @WrapOperation(method = "playLocalSound(DDDLnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FFZ)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;playSound(DDDLnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FFZJ)V"))
    private void flashback$recordWeatherSound(ClientLevel level, double x, double y, double z, SoundEvent sound,
                                              SoundSource source, float volume, float pitch, boolean distant, long seed,
                                              Operation<Void> original) {
        if (source == SoundSource.WEATHER && sound.location().getNamespace().equals("coolrain")) {
            if (ReplayEnvironment.active(FlashbackEnvironment.RAIN_AUDIO)) return;
            var recorder = Flashback.RECORDER;
            if (recorder != null && !recorder.isPaused()) {
                var holder = BuiltInRegistries.SOUND_EVENT.get(sound.location()).<Holder<SoundEvent>>map(entry -> entry)
                    .orElseGet(() -> Holder.direct(sound));
                Minecraft.getInstance().execute(() -> {
                    if (Flashback.RECORDER == recorder && !recorder.isPaused()) {
                        recorder.writeSound(holder, source, x, y, z, volume, pitch, seed);
                    }
                });
            }
        }
        original.call(level, x, y, z, sound, source, volume, pitch, distant, seed);
    }
}
