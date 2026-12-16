package com.moulberry.flashback.mixin.compat.terrain;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.compat.SprezReplayTerrain;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@IfModLoaded("voxyseedgen")
@Pseudo
@Mixin(targets = "mobius.voxyseedgen.voxy.SeedFill", remap = false)
abstract class MixinVoxySeedFill {
    @Inject(method = "start(IIZ)Lnet/minecraft/network/chat/Component;", at = @At("HEAD"), cancellable = true, require = 0)
    private static void flashback$useRecordedLods(int distance, int threads, boolean automatic, CallbackInfoReturnable<Component> cir) {
        if (Flashback.getReplayServer() != null) {
            cir.setReturnValue(Component.literal("Flashback replays use recorded chunks and Voxy's saved terrain."));
        } else if (SprezReplayTerrain.isSprezWorld(Minecraft.getInstance().level)) {
            cir.setReturnValue(Component.literal("Sprez terrain uses Voxy's real chunk data. Fast seed sampling is unavailable in this dimension."));
        }
    }

    @Inject(method = "followPlayer", at = @At("HEAD"), cancellable = true, require = 0)
    private static void flashback$skipReplayRefill(Minecraft client, CallbackInfo ci) {
        if (Flashback.getReplayServer() != null || SprezReplayTerrain.isSprezWorld(client.level)) ci.cancel();
    }
}
