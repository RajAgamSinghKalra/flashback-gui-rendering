package com.moulberry.flashback.packet;

import com.moulberry.flashback.Flashback;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public record FlashbackLeafSpawn(Identifier leafType, BlockState state, double x, double y, double z) implements CustomPacketPayload {
    public static final Type<FlashbackLeafSpawn> TYPE = new Type<>(Flashback.createIdentifier("leaf_spawn"));
    public static final StreamCodec<RegistryFriendlyByteBuf, FlashbackLeafSpawn> STREAM_CODEC = StreamCodec.of(
        (buffer, effect) -> {
            buffer.writeIdentifier(effect.leafType);
            buffer.writeVarInt(Block.getId(effect.state));
            buffer.writeDouble(effect.x);
            buffer.writeDouble(effect.y);
            buffer.writeDouble(effect.z);
        },
        buffer -> new FlashbackLeafSpawn(buffer.readIdentifier(), Block.stateById(buffer.readVarInt()),
            buffer.readDouble(), buffer.readDouble(), buffer.readDouble()));

    @Override
    public Type<FlashbackLeafSpawn> type() {
        return TYPE;
    }
}
