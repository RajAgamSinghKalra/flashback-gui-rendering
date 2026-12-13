package com.moulberry.flashback.mixin.compat.animation;

import com.moulberry.flashback.compat.BetterCombatReplay;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.minecraft.client.player.AbstractClientPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@IfModLoaded("bettercombat")
@Mixin(value = AbstractClientPlayer.class, priority = 900)
public class MixinBetterCombatAction {
    @Inject(method = "playAttackAnimation", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private void flashback$recordAttack(String name, @Coerce Object hand, float length, float upswing, CallbackInfo ci) {
        if (BetterCombatReplay.recordTrigger((AbstractClientPlayer)(Object)this, name, ((Enum<?>)hand).ordinal(), length, upswing)) {
            ci.cancel();
        }
    }

    @Inject(method = "stopAttackAnimation", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private void flashback$recordInterruption(float length, CallbackInfo ci) {
        if (BetterCombatReplay.recordTrigger((AbstractClientPlayer)(Object)this, "", 0, length, 0)) ci.cancel();
    }
}
