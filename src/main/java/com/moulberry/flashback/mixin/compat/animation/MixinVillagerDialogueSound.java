package com.moulberry.flashback.mixin.compat.animation;

import com.moulberry.flashback.compat.ReplayVillagerNews;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@IfModLoaded(ReplayVillagerNews.MOD_ID)
@Pseudo
@Mixin(targets = "com.vnap.client.DialogueSoundState", remap = false)
abstract class MixinVillagerDialogueSound {
    @Redirect(method = {"start", "tick", "tryStart"}, at = @At(value = "INVOKE", target = "Ljava/lang/System;nanoTime()J"), require = 0)
    private static long flashback$soundClock() {
        return ReplayVillagerNews.clock();
    }
}
