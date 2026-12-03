package com.moulberry.flashback.mixin.compat.menus;

import com.moulberry.flashback.compat.ReplayParticleTicks;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@IfModLoaded("shatterlib")
@Pseudo
@Mixin(targets = {
    "it.hurts.shatterbyte.shatterlib.module.chromatic_aberration.ChromaticAberration",
    "it.hurts.shatterbyte.shatterlib.module.camera_shake.CameraShake"
}, remap = false)
public abstract class MixinReplayChromaticAberration {
    @Inject(method = "update", at = @At("HEAD"), cancellable = true, require = 0)
    private void flashback$pauseChromaticAberrationWithReplay(Player player, CallbackInfoReturnable<Boolean> cir) {
        if (!ReplayParticleTicks.allowAsyncTick(Minecraft.getInstance())) cir.setReturnValue(false);
    }
}
