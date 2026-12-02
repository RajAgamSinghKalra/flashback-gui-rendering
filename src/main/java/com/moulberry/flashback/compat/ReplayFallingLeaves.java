package com.moulberry.flashback.compat;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.packet.FlashbackEnvironment;
import com.moulberry.flashback.packet.FlashbackLeafSpawn;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Method;
import java.util.Map;

public final class ReplayFallingLeaves {
    private static final @Nullable Native API = load();
    private static final ThreadLocal<Boolean> applying = new ThreadLocal<>();

    private record Native(Map<ParticleType<?>, Identifier> types, Method spawn) {}

    public static boolean available() {
        return API != null;
    }

    public static boolean allowLocalEmission() {
        return !ReplayEnvironment.active(FlashbackEnvironment.LEAF_SPAWNS) || Boolean.TRUE.equals(applying.get());
    }

    public static void record(BlockParticleOption options, double x, double y, double z) {
        var recorder = Flashback.RECORDER;
        if (API == null || recorder == null || recorder.isPaused()) return;
        var id = API.types.get(options.getType());
        if (id != null) recorder.writePacketAsync(new ClientboundCustomPayloadPacket(new FlashbackLeafSpawn(id, options.getState(), x, y, z)),
            ConnectionProtocol.PLAY);
    }

    @SuppressWarnings("unchecked")
    public static void replay(FlashbackLeafSpawn effect) {
        if (API == null) return;
        for (var entry : API.types.entrySet()) {
            if (!entry.getValue().equals(effect.leafType())) continue;
            var type = (ParticleType<BlockParticleOption>)entry.getKey();
            applying.set(true);
            try {
                API.spawn.invoke(null, new BlockParticleOption(type, effect.state()), effect.x(), effect.y(), effect.z(),
                    RandomSource.create());
            } catch (ReflectiveOperationException e) {
                Flashback.LOGGER.warn("Could not play the recorded Falling Leaves particle {}", effect.leafType(), e);
            } finally {
                applying.remove();
            }
            return;
        }
    }

    @SuppressWarnings("unchecked")
    private static @Nullable Native load() {
        if (!FabricLoader.getInstance().isModLoaded("fallingleaves")) return null;
        try {
            var types = (Map<ParticleType<?>, Identifier>)Class.forName("randommcsomethin.fallingleaves.init.Leaves").getField("LEAVES").get(null);
            var spawn = Class.forName("randommcsomethin.fallingleaves.util.LeafUtil").getMethod("spawnParticle",
                BlockParticleOption.class, double.class, double.class, double.class, RandomSource.class);
            return new Native(types, spawn);
        } catch (ReflectiveOperationException | LinkageError e) {
            Flashback.LOGGER.warn("Could not bind Falling Leaves' replay emission adapter", e);
            return null;
        }
    }
}
