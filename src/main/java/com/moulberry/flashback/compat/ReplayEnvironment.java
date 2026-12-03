package com.moulberry.flashback.compat;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.packet.FlashbackEnvironment;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static com.moulberry.flashback.packet.FlashbackEnvironment.*;

public final class ReplayEnvironment {
    private static final Field[] LEAVES = fields("fallingleaves", "randommcsomethin.fallingleaves.util.Wind", "windX", "windZ");
    private static final Field[] RAIN = fields("particlerain", "pigcart.particlerain.ParticleSpawner", "afterWeatherTicksLeft",
        "particleCount", "heightCache", "ticksUntilSkyFXIdle", "ticksUntilSurfaceFXIdle", "spawnAttemptsUntilBlockFXIdle");
    private static final boolean COOL_RAIN = FabricLoader.getInstance().isModLoaded("coolrain");
    private static final Field[] ASYNC_RAIN = RAIN.length == 0 ? new Field[0] :
        fields("asyncparticles", "fun.qu_an.minecraft.asyncparticles.client.compat.particlerain.ParticleRainCompat", "particleCount");
    private static final @Nullable Method CLEAR_RAIN_WIND = loadRainWindReset();

    private static volatile @Nullable ClientLevel level;
    private static volatile @Nullable FlashbackEnvironment current;

    public static @Nullable FlashbackEnvironment capture() {
        byte[] glass = ReplayWeatherGlass.capture();
        int flags = (LEAVES.length > 0 ? LEAF_WIND : 0) | (RAIN.length > 0 ? WET_WEATHER : 0)
            | (COOL_RAIN ? RAIN_AUDIO : 0) | (glass.length > 0 ? GLASS : 0)
            | (ReplayFallingLeaves.available() ? LEAF_SPAWNS : 0);
        if (flags == 0) return null;
        try {
            return new FlashbackEnvironment(flags, LEAVES.length > 0 ? LEAVES[0].getFloat(null) : 0f,
                LEAVES.length > 0 ? LEAVES[1].getFloat(null) : 0f, RAIN.length > 0 ? RAIN[0].getInt(null) : 0, glass);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException("Could not capture the environmental effect state", e);
        }
    }

    public static boolean same(FlashbackEnvironment first, @Nullable FlashbackEnvironment second) {
        return second != null && first.flags() == second.flags() && first.windX() == second.windX()
            && first.windZ() == second.windZ() && first.wetTicks() == second.wetTicks() && Arrays.equals(first.glass(), second.glass());
    }

    public static boolean active(int flag) {
        var state = current;
        return state != null && (state.flags() & flag) != 0 && Flashback.isInReplay()
            && level == Minecraft.getInstance().level;
    }

    public static void apply(Minecraft client, FlashbackEnvironment state) {
        if (client.level == null) return;
        byte[] previousGlass = level == client.level && current != null ? current.glass() : null;
        level = client.level;
        current = state;
        try {
            if ((state.flags() & LEAF_WIND) != 0 && LEAVES.length > 0) {
                LEAVES[0].setFloat(null, state.windX());
                LEAVES[1].setFloat(null, state.windZ());
            }
            if ((state.flags() & WET_WEATHER) != 0 && RAIN.length > 0) {
                RAIN[0].setInt(null, state.wetTicks());
            }
        } catch (IllegalAccessException e) {
            throw new IllegalStateException("Could not restore the environmental effect state", e);
        }
        if (state.glass().length > 0 && !Arrays.equals(previousGlass, state.glass())) {
            ReplayWeatherGlass.restore(client, state.glass());
        }
    }

    public static void forgetLevel(Minecraft client) {
        if (level != client.level) {
            level = null;
            current = null;
        }
    }

    public static void clearParticleCaches() {
        if (RAIN.length == 0) return;
        try {
            ((Map<?, ?>)RAIN[2].get(null)).clear();
            RAIN[1].setInt(null, 0);
            RAIN[3].setInt(null, 0);
            RAIN[4].setInt(null, 0);
            RAIN[5].setInt(null, 0);
            if (ASYNC_RAIN.length != 0) ((AtomicInteger)ASYNC_RAIN[0].get(null)).set(0);
            if (CLEAR_RAIN_WIND != null) CLEAR_RAIN_WIND.invoke(null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Could not clear Particle Rain's replay cache", e);
        }
    }

    private static @Nullable Method loadRainWindReset() {
        if (RAIN.length == 0) return null;
        try {
            return Class.forName("pigcart.particlerain.WindManager").getMethod("clear");
        } catch (ReflectiveOperationException | LinkageError e) {
            Flashback.LOGGER.warn("Could not bind Particle Rain's wind cache", e);
            return null;
        }
    }

    private static Field[] fields(String mod, String owner, String... names) {
        if (!FabricLoader.getInstance().isModLoaded(mod)) return new Field[0];
        try {
            Class<?> type = Class.forName(owner);
            var fields = new Field[names.length];
            for (int i = 0; i < fields.length; i++) {
                fields[i] = type.getDeclaredField(names[i]);
                fields[i].setAccessible(true);
            }
            return fields;
        } catch (ReflectiveOperationException | LinkageError e) {
            Flashback.LOGGER.warn("Could not bind the replay adapter for {}", mod, e);
            return new Field[0];
        }
    }
}
