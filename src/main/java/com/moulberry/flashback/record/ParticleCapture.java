package com.moulberry.flashback.record;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.packet.FlashbackParticleBatch;
import com.moulberry.flashback.packet.FlashbackParticleBatch.Spawn;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

final class ParticleCapture {
    private static final Identifier CASCADE = Identifier.fromNamespaceAndPath("particular", "cascade");
    private final List<Spawn> pending = new ArrayList<>();
    private final IdentityHashMap<Particle, Integer> postFactorySpawns = new IdentityHashMap<>();
    private final Set<Identifier> completedTypes = new LinkedHashSet<>();
    private final Set<Identifier> fallbackTypes = new HashSet<>();
    private int estimatedBytes;
    private @Nullable ClientLevel level;

    synchronized void record(ClientLevel level, Identifier id, ParticleOptions options, Particle particle,
                             double x, double y, double z, double vx, double vy, double vz) {
        if (this.fallbackTypes.contains(id)) return;
        if (this.level != level) {
            // The replay world can only accept a batch for its active dimension.
            for (Spawn spawn : this.pending) fallback(spawn.type(), "the dimension changed before the batch flushed", null);
            this.pending.clear();
            this.postFactorySpawns.clear();
            this.estimatedBytes = 0;
            this.level = level;
        }
        boolean trackAdjustments = id.equals(CASCADE);
        int size = 55 + (id.getNamespace().length() + id.getPath().length()) * 3 + (trackAdjustments ? 32 : 0);
        if (this.pending.size() >= FlashbackParticleBatch.MAX_SPAWNS
            || this.estimatedBytes + size >= FlashbackParticleBatch.MAX_BATCH_BYTES - 1024) {
            fallback(id, "the per-tick recording limit was reached", null);
            return;
        }

        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(32, FlashbackParticleBatch.MAX_OPTIONS_BYTES), level.registryAccess());
        try {
            encode(buffer, options);
            size += buffer.readableBytes();
            if (this.estimatedBytes + size >= FlashbackParticleBatch.MAX_BATCH_BYTES - 1024) {
                fallback(id, "the per-tick recording limit was reached", null);
                return;
            }
            if (trackAdjustments) this.postFactorySpawns.put(particle, this.pending.size());
            this.pending.add(new Spawn(id, ByteBufUtil.getBytes(buffer), x, y, z, vx, vy, vz));
            this.estimatedBytes += size;
        } catch (RuntimeException e) {
            fallback(id, "its particle options could not be encoded", e);
        } finally {
            buffer.release();
        }
    }

    synchronized void scale(Particle particle, float multiplier) {
        var index = this.postFactorySpawns.get(particle);
        if (index == null) return;
        var spawn = this.pending.get(index);
        float scale = spawn.scale() * multiplier;
        if (Float.isFinite(scale)) this.pending.set(index, spawn.adjusted(scale, spawn.speed()));
    }

    synchronized void speed(Particle particle, double x, double y, double z) {
        var index = this.postFactorySpawns.get(particle);
        if (index == null || !Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) return;
        var spawn = this.pending.get(index);
        this.pending.set(index, spawn.adjusted(spawn.scale(), new Vec3(x, y, z)));
    }

    @SuppressWarnings("unchecked")
    private static <T extends ParticleOptions> void encode(RegistryFriendlyByteBuf buffer, T options) {
        var type = (ParticleType<T>)options.getType();
        type.streamCodec().encode(buffer, options);
    }

    private void fallback(Identifier id, String reason, @Nullable RuntimeException failure) {
        if (this.fallbackTypes.add(id)) {
            this.completedTypes.remove(id);
            Flashback.LOGGER.warn("Replay will regenerate particle type {} because {}", id, reason, failure);
        }
    }

    synchronized @Nullable FlashbackParticleBatch drain(ClientLevel level) {
        if (this.pending.isEmpty()) return null;
        if (this.level != level) {
            for (Spawn spawn : this.pending) fallback(spawn.type(), "the dimension changed before the batch flushed", null);
        }
        var spawns = this.pending.stream().filter(spawn -> !this.fallbackTypes.contains(spawn.type())).toList();
        for (Spawn spawn : spawns) this.completedTypes.add(spawn.type());
        this.pending.clear();
        this.postFactorySpawns.clear();
        this.estimatedBytes = 0;
        this.level = null;
        return spawns.isEmpty() ? null : new FlashbackParticleBatch(level.dimension().identifier(), spawns);
    }

    synchronized Set<Identifier> recordedTypes() {
        return new LinkedHashSet<>(this.completedTypes);
    }
}
