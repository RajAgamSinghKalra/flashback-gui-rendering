package com.moulberry.flashback.compat;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.packet.CameraPresentation.Music;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.resources.sounds.SoundInstance;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Field;

public final class CinematicMusicState {
    public interface Clock {
        int flashback$getMusicTicks();
    }

    private static final boolean LOADED = FabricLoader.getInstance().isModLoaded("ji-afk-cinematic");
    private static boolean attempted;
    private static @Nullable Field currentInstance;
    private @Nullable SoundInstance lastInstance;
    private int startTick;

    public @Nullable Music capture(double sampleTime, float partialTick) {
        if (!LOADED) return null;
        try {
            if (!attempted) {
                attempted = true;
                currentInstance = Class.forName("com.ji.afkcinematic.music.CinematicMusicManager").getDeclaredField("currentInstance");
                currentInstance.setAccessible(true);
            }
            if (currentInstance == null) return null;
            if (!(currentInstance.get(null) instanceof SoundInstance instance)
                || !(instance instanceof Clock clock) || instance.getSound() == null) {
                this.lastInstance = null;
                return null;
            }

            int age = clock.flashback$getMusicTicks();
            if (this.lastInstance != instance) {
                this.lastInstance = instance;
                this.startTick = (int)Math.floor(sampleTime) - age;
            }
            return new Music(instance.getSound().getPath(), this.startTick, (age + partialTick) / 20f, instance.getVolume());
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            currentInstance = null;
            Flashback.LOGGER.warn("Ji AFK Cinematic soundtrack capture is unavailable", e);
            return null;
        }
    }
}
