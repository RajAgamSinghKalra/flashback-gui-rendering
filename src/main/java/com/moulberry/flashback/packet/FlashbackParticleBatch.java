package com.moulberry.flashback.packet;

import com.moulberry.flashback.Flashback;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public record FlashbackParticleBatch(Identifier dimension, List<Spawn> spawns) implements CustomPacketPayload {
    public static final int MAX_SPAWNS = 4096;
    public static final int MAX_OPTIONS_BYTES = 2048;
    public static final int MAX_BATCH_BYTES = 640 * 1024;
    public static final Type<FlashbackParticleBatch> TYPE = new Type<>(Flashback.createIdentifier("particle_batch"));
    public static final StreamCodec<RegistryFriendlyByteBuf, FlashbackParticleBatch> STREAM_CODEC = StreamCodec.of(
        (buffer, batch) -> {
            buffer.writeIdentifier(batch.dimension);
            buffer.writeVarInt(batch.spawns.size());
            for (Spawn spawn : batch.spawns) {
                buffer.writeIdentifier(spawn.type);
                buffer.writeByteArray(spawn.options);
                buffer.writeDouble(spawn.x).writeDouble(spawn.y).writeDouble(spawn.z);
                buffer.writeDouble(spawn.vx).writeDouble(spawn.vy).writeDouble(spawn.vz);
            }
            int adjustments = 0;
            for (Spawn spawn : batch.spawns) {
                if (spawn.scale != 1f || spawn.speed != null) adjustments++;
            }
            if (adjustments > 0) {
                buffer.writeVarInt(adjustments);
                for (int i = 0; i < batch.spawns.size(); i++) {
                    Spawn spawn = batch.spawns.get(i);
                    if (spawn.scale == 1f && spawn.speed == null) continue;
                    buffer.writeVarInt(i).writeFloat(spawn.scale).writeBoolean(spawn.speed != null);
                    if (spawn.speed != null) buffer.writeDouble(spawn.speed.x).writeDouble(spawn.speed.y).writeDouble(spawn.speed.z);
                }
            }
        },
        buffer -> {
            Identifier dimension = buffer.readIdentifier();
            int size = buffer.readVarInt();
            if (size < 0 || size > MAX_SPAWNS || buffer.readableBytes() > MAX_BATCH_BYTES) {
                throw new IllegalArgumentException("Invalid recorded particle batch size");
            }
            List<Spawn> spawns = new ArrayList<>(size);
            for (int i = 0; i < size; i++) {
                spawns.add(new Spawn(buffer.readIdentifier(), buffer.readByteArray(MAX_OPTIONS_BYTES),
                    buffer.readDouble(), buffer.readDouble(), buffer.readDouble(),
                    buffer.readDouble(), buffer.readDouble(), buffer.readDouble()));
            }
            // Earlier recordings end immediately after the spawns.
            if (buffer.isReadable()) {
                int adjustments = buffer.readVarInt();
                if (adjustments < 0 || adjustments > size) throw new IllegalArgumentException("Invalid particle adjustment count");
                int previousIndex = -1;
                for (int i = 0; i < adjustments; i++) {
                    int index = buffer.readVarInt();
                    float scale = buffer.readFloat();
                    Vec3 speed = buffer.readBoolean() ? new Vec3(buffer.readDouble(), buffer.readDouble(), buffer.readDouble()) : null;
                    if (index <= previousIndex || index >= size || !Float.isFinite(scale) || speed != null && !isFinite(speed)) {
                        throw new IllegalArgumentException("Invalid particle adjustment");
                    }
                    spawns.set(index, spawns.get(index).adjusted(scale, speed));
                    previousIndex = index;
                }
            }
            return new FlashbackParticleBatch(dimension, spawns);
        });

    private static boolean isFinite(Vec3 speed) {
        return Double.isFinite(speed.x) && Double.isFinite(speed.y) && Double.isFinite(speed.z);
    }

    public record Spawn(Identifier type, byte[] options, double x, double y, double z, double vx, double vy, double vz,
                        float scale, @Nullable Vec3 speed) {
        public Spawn(Identifier type, byte[] options, double x, double y, double z, double vx, double vy, double vz) {
            this(type, options, x, y, z, vx, vy, vz, 1f, null);
        }

        public Spawn adjusted(float scale, @Nullable Vec3 speed) {
            return new Spawn(type, options, x, y, z, vx, vy, vz, scale, speed);
        }
    }

    @Override
    public Type<FlashbackParticleBatch> type() {
        return TYPE;
    }
}
