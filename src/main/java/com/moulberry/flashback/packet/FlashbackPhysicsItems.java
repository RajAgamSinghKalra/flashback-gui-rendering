package com.moulberry.flashback.packet;

import com.moulberry.flashback.Flashback;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.HashMap;
import java.util.Map;
import java.util.function.IntFunction;

public record FlashbackPhysicsItems(Map<Integer, Float> rotations) implements CustomPacketPayload {
    public static final int MAX_ITEMS = 16384;
    public static final Type<FlashbackPhysicsItems> TYPE = new Type<>(Flashback.createIdentifier("physics_items"));
    public static final StreamCodec<RegistryFriendlyByteBuf, FlashbackPhysicsItems> STREAM_CODEC =
        ByteBufCodecs.map((IntFunction<Map<Integer, Float>>) HashMap::new, ByteBufCodecs.VAR_INT, ByteBufCodecs.FLOAT, MAX_ITEMS)
            .map(FlashbackPhysicsItems::new, FlashbackPhysicsItems::rotations).cast();

    @Override
    public Type<FlashbackPhysicsItems> type() {
        return TYPE;
    }
}
