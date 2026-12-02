package com.moulberry.flashback.packet;

import com.moulberry.flashback.Flashback;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Marks the start of a new checkpoint for the client-only map and distant-entity caches. */
public enum FlashbackResetWorldOverlays implements CustomPacketPayload {
    INSTANCE;

    public static final Type<FlashbackResetWorldOverlays> TYPE = new Type<>(Flashback.createIdentifier("reset_world_overlays"));
    public static final StreamCodec<RegistryFriendlyByteBuf, FlashbackResetWorldOverlays> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public Type<FlashbackResetWorldOverlays> type() {
        return TYPE;
    }
}
