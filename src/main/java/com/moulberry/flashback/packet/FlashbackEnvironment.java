package com.moulberry.flashback.packet;

import com.moulberry.flashback.Flashback;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record FlashbackEnvironment(int flags, float windX, float windZ, int wetTicks, byte[] glass) implements CustomPacketPayload {
    public static final int LEAF_WIND = 1;
    public static final int WET_WEATHER = 2;
    public static final int RAIN_AUDIO = 4;
    public static final int GLASS = 8;
    public static final int LEAF_SPAWNS = 16;
    public static final int MAX_GLASS_BYTES = 768 * 1024;
    public static final Type<FlashbackEnvironment> TYPE = new Type<>(Flashback.createIdentifier("environment"));
    public static final StreamCodec<RegistryFriendlyByteBuf, FlashbackEnvironment> STREAM_CODEC = StreamCodec.of(
        (buffer, state) -> {
            buffer.writeVarInt(state.flags);
            buffer.writeFloat(state.windX);
            buffer.writeFloat(state.windZ);
            buffer.writeVarInt(state.wetTicks);
            buffer.writeByteArray(state.glass);
        },
        buffer -> new FlashbackEnvironment(buffer.readVarInt(), buffer.readFloat(), buffer.readFloat(),
            buffer.readVarInt(), buffer.readByteArray(MAX_GLASS_BYTES)));

    @Override
    public Type<FlashbackEnvironment> type() {
        return TYPE;
    }
}
