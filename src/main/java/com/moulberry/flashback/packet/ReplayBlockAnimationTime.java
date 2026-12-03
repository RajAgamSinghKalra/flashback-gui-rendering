package com.moulberry.flashback.packet;

import com.moulberry.flashback.Flashback;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Carries the source tick even when several replay ticks reach the client together. */
public record ReplayBlockAnimationTime(int tick, boolean reset) implements CustomPacketPayload {
    public static final Type<ReplayBlockAnimationTime> TYPE = new Type<>(Flashback.createIdentifier("block_animation_time"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ReplayBlockAnimationTime> STREAM_CODEC =
        StreamCodec.composite(ByteBufCodecs.VAR_INT, ReplayBlockAnimationTime::tick,
            ByteBufCodecs.BOOL, ReplayBlockAnimationTime::reset, ReplayBlockAnimationTime::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
