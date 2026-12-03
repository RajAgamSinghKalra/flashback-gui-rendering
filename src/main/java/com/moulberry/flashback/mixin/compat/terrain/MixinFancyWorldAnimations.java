package com.moulberry.flashback.mixin.compat.terrain;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.compat.ReplayWorldAnimations;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@IfModLoaded("fwa")
@Pseudo
@Mixin(targets = "fr.madu59.fwa.FancyWorldAnimationsClient", remap = false)
public abstract class MixinFancyWorldAnimations {
    @Inject(method = "getPartialTick", at = @At("HEAD"), cancellable = true)
    private static void flashback$timeline(CallbackInfoReturnable<Double> cir) {
        var replay = Flashback.getReplayServer();
        if (replay != null) cir.setReturnValue(ReplayWorldAnimations.visualTick(replay));
    }

    @Inject(method = "onBlockUpdate(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/block/state/BlockState;Z)V",
        at = @At("HEAD"), cancellable = true)
    private static void flashback$keepReplayUpdatesOnClient(CallbackInfo ci) {
        if (Flashback.isInReplay() && !Minecraft.getInstance().isSameThread()) ci.cancel();
    }

    @ModifyExpressionValue(method = "onBlockUpdate(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/block/state/BlockState;Z)V",
        at = @At(value = "INVOKE", target = "Lfr/madu59/fwa/FancyWorldAnimationsClient;getPartialTick()D"))
    private static double flashback$useBlockPacketTick(double visualTick) {
        return Flashback.isInReplay() ? ReplayWorldAnimations.blockUpdateTick(visualTick) : visualTick;
    }
}
