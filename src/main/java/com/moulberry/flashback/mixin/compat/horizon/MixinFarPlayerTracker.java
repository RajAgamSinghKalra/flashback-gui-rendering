package com.moulberry.flashback.mixin.compat.horizon;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.moulberry.flashback.Flashback;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@IfModLoaded("livinghorizon")
@Pseudo
@Mixin(targets = "fr.clixmods.livinghorizon.track.FarPlayerTracker", remap = false)
public abstract class MixinFarPlayerTracker {
    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;isPaused()Z"))
    private boolean flashback$updatePlayersAfterPausedSeek(Minecraft client, Operation<Boolean> original) {
        var replay = Flashback.getReplayServer();
        return replay == null ? original.call(client) : !replay.doClientRendering();
    }
}
