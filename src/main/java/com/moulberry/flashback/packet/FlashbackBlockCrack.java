package com.moulberry.flashback.packet;

import com.moulberry.flashback.Flashback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public record FlashbackBlockCrack(BlockPos pos, Direction side, BlockState state) implements CustomPacketPayload {
    public static final Type<FlashbackBlockCrack> TYPE = new Type<>(Flashback.createIdentifier("block_crack"));
    public static final StreamCodec<RegistryFriendlyByteBuf, FlashbackBlockCrack> STREAM_CODEC = StreamCodec.of(
        (buffer, effect) -> {
            buffer.writeBlockPos(effect.pos);
            buffer.writeEnum(effect.side);
            buffer.writeVarInt(Block.getId(effect.state));
        },
        buffer -> new FlashbackBlockCrack(buffer.readBlockPos(), buffer.readEnum(Direction.class), Block.stateById(buffer.readVarInt())));

    @Override
    public Type<FlashbackBlockCrack> type() {
        return TYPE;
    }
}
