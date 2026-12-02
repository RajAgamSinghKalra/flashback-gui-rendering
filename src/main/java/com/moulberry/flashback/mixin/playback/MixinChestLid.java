package com.moulberry.flashback.mixin.playback;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.playback.ReplayServer;
import com.moulberry.flashback.visuals.CameraStateHandler;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.EnderChestBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({ChestBlockEntity.class, EnderChestBlockEntity.class})
public class MixinChestLid {
    @Inject(method = "getOpenNess", at = @At("HEAD"), cancellable = true)
    private void flashback$useReplayLid(float partialTick, CallbackInfoReturnable<Float> cir) {
        BlockEntity chest = (BlockEntity)(Object)this;
        var level = chest.getLevel();
        if (level == null || !level.isClientSide()) return;

        var server = Flashback.getReplayServer();
        var block = chest.getBlockState().getBlock();
        if (server != null && ReplayServer.tracksChestLid(block)) {
            double time = CameraStateHandler.currentReplaySampleTime(partialTick);
            cir.setReturnValue(server.getChestLidOpenness(level.dimension(), chest.getBlockPos(), block, time));
        }
    }
}
