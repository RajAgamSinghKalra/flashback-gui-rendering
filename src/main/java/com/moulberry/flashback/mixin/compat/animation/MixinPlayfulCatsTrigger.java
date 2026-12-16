package com.moulberry.flashback.mixin.compat.animation;

import com.moulberry.flashback.compat.PlayfulCatsReplay;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@IfModLoaded("playfulcats")
@Pseudo
@Mixin(targets = "dev.playfulcats.client.ClientAnimState", remap = false)
abstract class MixinPlayfulCatsTrigger {
    @Inject(method = "set", at = @At("RETURN"), require = 0)
    private static void flashback$record(int entityId, int animation, CallbackInfo ci) {
        PlayfulCatsReplay.recordStart(entityId, animation);
    }
}
