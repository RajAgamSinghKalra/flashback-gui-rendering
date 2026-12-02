package com.moulberry.flashback.mixin.compat.diorama;

import com.moulberry.flashback.Flashback;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@IfModLoaded("diorama")
@Pseudo
@Mixin(targets = "dev.diorama.WorldKey", remap = false)
public abstract class MixinWorldKey {
    @Inject(method = "current(Lnet/minecraft/client/multiplayer/ClientLevel;)Ljava/lang/String;", at = @At("HEAD"), cancellable = true)
    private static void flashback$isolateReplayTiles(ClientLevel level, CallbackInfoReturnable<String> cir) {
        var replay = Flashback.getReplayServer();
        if (replay != null) cir.setReturnValue("flashback-" + replay.getMetadata().replayIdentifier);
    }

    @Inject(method = "waiting", at = @At("HEAD"), cancellable = true)
    private static void flashback$useKnownReplayKey(ClientLevel level, CallbackInfoReturnable<Boolean> cir) {
        if (Flashback.isInReplay()) cir.setReturnValue(false);
    }
}
