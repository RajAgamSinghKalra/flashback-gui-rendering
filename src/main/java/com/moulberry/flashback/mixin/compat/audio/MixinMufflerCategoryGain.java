package com.moulberry.flashback.mixin.compat.audio;

import com.llamalad7.mixinextras.sugar.Local;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.minecraft.client.Options;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.sounds.SoundSource;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@IfModLoaded("extremesoundmuffler")
@Mixin(value = SoundEngine.class, priority = 900)
public abstract class MixinMufflerCategoryGain {
    @Shadow @Final private Options options;

    @ModifyArg(method = "calculateVolume(FLnet/minecraft/sounds/SoundSource;)F", index = 0, order = 1100,
        at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Mth;clamp(FFF)F", ordinal = 1))
    private float flashback$preserveCategoryGain(float modified, @Local(argsOnly = true) SoundSource source) {
        // ESM's first clamp applies the source muffling. Keep the separate category
        // factor from being replaced with the same muffled gain a second time.
        return this.options.getFinalSoundSourceVolume(source);
    }
}
