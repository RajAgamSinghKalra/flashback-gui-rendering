package com.moulberry.flashback.visuals;

import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import org.jetbrains.annotations.Nullable;

/** Scopes reproducible factory randomness to Living Wind and Windy particle spawns. */
public final class WindParticleRandom {
    private static final ThreadLocal<RandomSource> factoryRandom = new ThreadLocal<>();

    private WindParticleRandom() {}

    public static boolean applies(Identifier id) {
        return id != null && (id.getNamespace().equals("livingwind") || id.getNamespace().equals("windy"));
    }

    public static RandomSource seeded(Identifier id, double x, double y, double z, double vx, double vy, double vz) {
        long seed = mix(id.toString().hashCode(), x);
        seed = mix(mix(seed, y), z);
        seed = mix(mix(mix(seed, vx), vy), vz);
        return RandomSource.create(seed);
    }

    private static long mix(long seed, double value) {
        long mixed = seed ^ Double.doubleToRawLongBits(value);
        mixed = (mixed ^ (mixed >>> 30)) * 0xbf58476d1ce4e5b9L;
        mixed = (mixed ^ (mixed >>> 27)) * 0x94d049bb133111ebL;
        return mixed ^ (mixed >>> 31);
    }

    public static RandomSource swap(RandomSource replacement) {
        var previous = factoryRandom.get();
        if (replacement == null) factoryRandom.remove();
        else factoryRandom.set(replacement);
        return previous;
    }

    public static @Nullable RandomSource forConstructor() {
        var random = factoryRandom.get();
        return random == null ? null : RandomSource.create(random.nextLong());
    }
}
