package com.moulberry.flashback.mixin.compat.animation;

import com.moulberry.flashback.compat.BetterCombatReplay;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@IfModLoaded("bettercombat")
@Mixin(FirstPersonHandsAndItemsRenderer.class)
public class MixinBetterCombatHands {
    @Inject(method = "submitHandsWithItems", at = @At("HEAD"), cancellable = true, require = 0)
    private void flashback$useCombatModelHands(CallbackInfo ci) {
        if (BetterCombatReplay.ownsFirstPersonHands()) ci.cancel();
    }
}
