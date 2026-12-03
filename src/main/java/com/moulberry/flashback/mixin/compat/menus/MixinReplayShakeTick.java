package com.moulberry.flashback.mixin.compat.menus;

import com.moulberry.flashback.compat.ReplayParticleTicks;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "it.hurts.octostudios.perception.common.modules.shake.Shake", remap = false)
public abstract class MixinReplayShakeTick {
    @Inject(method = "update", at = @At("HEAD"), cancellable = true, require = 0)
    private void flashback$pauseShakeWithReplay(Player player, CallbackInfo ci) {
        if (!ReplayParticleTicks.allowAsyncTick(Minecraft.getInstance())) ci.cancel();
    }
}
