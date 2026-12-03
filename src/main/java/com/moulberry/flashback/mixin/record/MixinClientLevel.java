package com.moulberry.flashback.mixin.record;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.packet.FlashbackBlockCrack;
import com.moulberry.flashback.record.Recorder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.prediction.BlockStatePredictionHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundSoundEntityPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientLevel.class)
public class MixinClientLevel {
    @Unique private boolean flashback$recordingLevelEvent;

    @Shadow
    @Final
    private Minecraft minecraft;

    @Shadow
    @Final
    private BlockStatePredictionHandler blockStatePredictionHandler;

    @Inject(method = "setBlock", at = @At("HEAD"))
    public void setBlock(BlockPos blockPos, BlockState blockState, int i, int j, CallbackInfoReturnable<Boolean> cir) {
        if (this.blockStatePredictionHandler.isPredicting()) {
            Recorder recorder = Flashback.RECORDER;
            if (recorder != null && !recorder.isPaused()) {
                recorder.writePacketAsync(new ClientboundBlockUpdatePacket(blockPos.immutable(), blockState), ConnectionProtocol.PLAY);
            }
        }
    }

    @WrapMethod(method = "levelEvent")
    private void flashback$recordLevelEvent(Entity player, int type, BlockPos blockPos, int data, Operation<Void> original) {
        var recorder = Flashback.RECORDER;
        if (recorder == null || recorder.isPaused()) {
            original.call(player, type, blockPos, data);
            return;
        }
        recorder.writeLevelEvent(type, blockPos, data, false);
        boolean previous = this.flashback$recordingLevelEvent;
        this.flashback$recordingLevelEvent = true;
        try {
            original.call(player, type, blockPos, data);
        } finally {
            this.flashback$recordingLevelEvent = previous;
        }
    }

    @WrapMethod(method = "addDestroyBlockEffect")
    private void flashback$recordDirectBlockDestruction(BlockPos pos, BlockState state, Operation<Void> original) {
        var recorder = Flashback.RECORDER;
        if (recorder != null && !recorder.isPaused() && !this.flashback$recordingLevelEvent) {
            // Local effects can reach this API directly. Feed the native particle-only
            // event back through the client so Physics Mod sees the original block.
            recorder.writeLevelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, pos.immutable(), Block.getId(state), false);
        }
        original.call(pos, state);
    }

    @Inject(method = "addBreakingParticles", at = @At("HEAD"))
    private void flashback$recordBlockCrack(BlockPos pos, Direction side, BlockState state, CallbackInfo ci) {
        Recorder recorder = Flashback.RECORDER;
        if (recorder != null && !recorder.isPaused()) {
            recorder.writePacketAsync(new ClientboundCustomPayloadPacket(new FlashbackBlockCrack(pos.immutable(), side, state)),
                ConnectionProtocol.PLAY);
        }
    }

    @Inject(method = "globalLevelEvent", at = @At("HEAD"))
    public void globalLevelEvent(int type, BlockPos blockPos, int data, CallbackInfo ci) {
        if (Flashback.RECORDER != null && !Flashback.RECORDER.isPaused()) {
            Flashback.RECORDER.writeLevelEvent(type, blockPos, data, true);
        }
    }

    @Inject(method = "playSeededSound(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/core/Holder;Lnet/minecraft/sounds/SoundSource;FFJ)V", at = @At("RETURN"))
    public void playSeededSoundEntity(@Nullable Entity player, Entity entity, Holder<SoundEvent> holder, SoundSource soundSource, float volume, float pitch, long seed, CallbackInfo ci) {
        if (player != null && player == this.minecraft.player && Flashback.RECORDER != null && !Flashback.RECORDER.isPaused()) {
            Flashback.RECORDER.writeEntitySound(holder, soundSource, entity, volume, pitch, seed);
        }
    }

    @Inject(method = "playSeededSound(Lnet/minecraft/world/entity/Entity;DDDLnet/minecraft/core/Holder;Lnet/minecraft/sounds/SoundSource;FFJ)V", at = @At("RETURN"))
    public void playSeededSoundNormal(@Nullable Entity player, double x, double y, double z, Holder<SoundEvent> holder, SoundSource soundSource, float volume, float pitch, long seed, CallbackInfo ci) {
        if (player != null && player == this.minecraft.player && Flashback.RECORDER != null && !Flashback.RECORDER.isPaused()) {
            Flashback.RECORDER.writeSound(holder, soundSource, x, y, z, volume, pitch, seed);
        }
    }

}
