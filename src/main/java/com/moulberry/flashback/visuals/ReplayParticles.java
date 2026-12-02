package com.moulberry.flashback.visuals;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.packet.FlashbackParticleBatch;
import io.netty.buffer.Unpooled;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.Identifier;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class ReplayParticles {
    private record Restoring(ParticleOptions options, FlashbackParticleBatch.Spawn spawn) {}

    private static final ThreadLocal<Restoring> restoring = new ThreadLocal<>();
    private static final Set<Identifier> unavailable = ConcurrentHashMap.newKeySet();
    private static volatile UUID warningReplay;

    public static boolean shouldAdd(Identifier type, ParticleOptions options, double x, double y, double z,
                                    double vx, double vy, double vz) {
        var server = Flashback.getReplayServer();
        if (server == null || !server.getMetadata().recordedParticleTypes.contains(type)
            || server.getMetadata().replayIdentifier.equals(warningReplay) && unavailable.contains(type)) return true;
        var replay = restoring.get();
        return replay != null && replay.options == options && replay.spawn.x() == x && replay.spawn.y() == y
            && replay.spawn.z() == z && replay.spawn.vx() == vx && replay.spawn.vy() == vy && replay.spawn.vz() == vz;
    }

    public static void apply(Minecraft minecraft, FlashbackParticleBatch batch) {
        var server = Flashback.getReplayServer();
        var level = minecraft.level;
        if (server == null || level == null || !level.dimension().identifier().equals(batch.dimension())) return;

        var metadata = server.getMetadata();
        if (!metadata.replayIdentifier.equals(warningReplay)) {
            warningReplay = metadata.replayIdentifier;
            unavailable.clear();
        }
        for (var spawn : batch.spawns()) {
            if (!metadata.recordedParticleTypes.contains(spawn.type()) || unavailable.contains(spawn.type())) continue;
            var type = BuiltInRegistries.PARTICLE_TYPE.getValue(spawn.type());
            if (type == null) {
                unavailable.add(spawn.type());
                Flashback.LOGGER.warn("The particle type {} from this replay is unavailable", spawn.type());
                continue;
            }

            var buffer = new RegistryFriendlyByteBuf(Unpooled.wrappedBuffer(spawn.options()), level.registryAccess());
            try {
                var options = type.streamCodec().decode(buffer);
                if (buffer.isReadable()) throw new IllegalArgumentException("Extra bytes in recorded particle options");
                restoring.set(new Restoring(options, spawn));
                var particle = minecraft.particleEngine.createParticle(options, spawn.x(), spawn.y(), spawn.z(), spawn.vx(), spawn.vy(), spawn.vz());
                if (particle != null) {
                    if (spawn.scale() != 1f) particle.scale(spawn.scale());
                    if (spawn.speed() != null) particle.setParticleSpeed(spawn.speed().x, spawn.speed().y, spawn.speed().z);
                }
            } catch (RuntimeException e) {
                unavailable.add(spawn.type());
                Flashback.LOGGER.warn("Could not restore particle type {} from this replay", spawn.type(), e);
            } finally {
                restoring.remove();
                buffer.release();
            }
        }
    }
}
