package com.moulberry.flashback.mixin.compat.animation;

import com.moulberry.flashback.compat.ReplayVillagerNews;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@IfModLoaded(ReplayVillagerNews.MOD_ID)
@Pseudo
@Mixin(targets = "com.vnap.client.DialogueAnimationState", remap = false)
abstract class MixinVillagerDialogueAnimation {
    @Inject(method = "start", at = @At("HEAD"), require = 0)
    private static void flashback$capture(@Coerce Object event, CallbackInfo ci) {
        ReplayVillagerNews.onDialogue(event);
    }

    @Redirect(method = {"start", "tick", "active"}, at = @At(value = "INVOKE", target = "Ljava/lang/System;nanoTime()J"), require = 0)
    private static long flashback$animationClock() {
        return ReplayVillagerNews.clock();
    }
}
