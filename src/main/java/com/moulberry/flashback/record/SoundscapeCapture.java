package com.moulberry.flashback.record;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.packet.FlashbackSoundscape;
import com.moulberry.flashback.packet.FlashbackSoundscape.Origin;
import com.moulberry.flashback.packet.FlashbackSoundscape.Sound;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SoundInstance;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;

final class SoundscapeCapture {
    private final List<Sound> effects = new ArrayList<>();
    private final IdentityHashMap<SoundInstance, Integer> channels = new IdentityHashMap<>();
    private List<Sound> ambience = List.of();
    private @Nullable List<Sound> lastWritten;
    private int nextChannel;
    private int observed;
    private int observedContinuous;
    private int fallback;
    private @Nullable ClientLevel level;

    void play(ClientLevel level, SoundInstance instance) {
        this.enterLevel(level);
        Origin origin = Origin.identify(instance);
        if (origin == null || origin.tracksActive(instance) || (this.fallback & origin.bit()) != 0) return;
        if (this.effects.size() >= FlashbackSoundscape.MAX_EFFECTS) {
            this.fallback(origin);
            return;
        }
        Sound sound = snapshot(instance, origin, 0);
        if (sound == null) this.fallback(origin);
        else {
            this.effects.add(sound);
            this.observed |= origin.bit();
        }
    }

    void observeAmbience(ClientLevel level, Iterable<SoundInstance> sounds) {
        this.enterLevel(level);
        var active = new IdentityHashMap<SoundInstance, Integer>();
        List<Sound> state = new ArrayList<>();
        for (SoundInstance instance : sounds) {
            var origin = Origin.identify(instance);
            if (origin == null || (this.fallback & origin.bit()) != 0 || !origin.tracksActive(instance)) continue;
            if (state.size() >= FlashbackSoundscape.MAX_AMBIENCE) {
                this.fallback(origin);
                continue;
            }
            Integer previous = this.channels.get(instance);
            int channel = previous != null ? previous : ++this.nextChannel;
            Sound sound = snapshot(instance, origin, channel);
            if (sound == null) {
                this.fallback(origin);
                continue;
            }
            active.put(instance, channel);
            state.add(sound);
            this.observed |= origin.bit();
            this.observedContinuous |= origin.bit();
        }
        this.channels.clear();
        this.channels.putAll(active);
        state.sort(java.util.Comparator.comparingInt(Sound::channel));
        this.ambience = state;
    }

    private static @Nullable Sound snapshot(SoundInstance sound, Origin origin, int channel) {
        var resolved = sound.getSound();
        if (resolved == null) return null;
        float volume = sound.getVolume();
        float pitch = sound.getPitch();
        double x = sound.getX(), y = sound.getY(), z = sound.getZ();
        int distance = resolved.getAttenuationDistance();
        if (!Float.isFinite(volume) || !Float.isFinite(pitch) || distance < 0 || distance > 65536 ||
                !Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) return null;
        return new Sound(origin, channel, sound.getIdentifier(), resolved.getLocation(), sound.getSource(),
            sound.getAttenuation(), sound.isRelative(), sound.isLooping(), resolved.shouldStream(), distance, volume, pitch, x, y, z);
    }

    private void fallback(Origin origin) {
        if ((this.fallback & origin.bit()) == 0) {
            this.fallback |= origin.bit();
            Flashback.LOGGER.warn("Using native playback for {} because its replay sound track is incomplete", origin);
        }
    }

    @Nullable FlashbackSoundscape drain(ClientLevel level) {
        this.enterLevel(level);
        List<Sound> state = null;
        if (!this.ambience.equals(this.lastWritten) && ((this.observedContinuous & ~this.fallback) != 0 || this.lastWritten != null)) {
            state = List.copyOf(this.ambience);
            this.lastWritten = state;
        }
        if (state == null && this.effects.isEmpty()) return null;
        List<Sound> outgoing = List.copyOf(this.effects);
        this.effects.clear();
        return new FlashbackSoundscape(level.dimension().identifier(), state, outgoing);
    }

    private void enterLevel(ClientLevel level) {
        if (this.level == level) return;
        this.level = level;
        this.effects.clear();
        this.channels.clear();
        this.ambience = List.of();
        this.lastWritten = null;
    }

    void beginChunk() {
        // A seek can start at any chunk. Its first tick carries full ambience.
        this.lastWritten = null;
    }

    int origins() {
        return this.observed & ~this.fallback;
    }
}
