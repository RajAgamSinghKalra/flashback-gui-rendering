package com.moulberry.flashback.sound;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.packet.FlashbackSoundscape;
import com.moulberry.flashback.packet.FlashbackSoundscape.Origin;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractSoundInstance;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.resources.sounds.TickableSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.util.valueproviders.ConstantFloat;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

public final class ReplaySoundscape {
    private static final Map<Integer, Ambience> playing = new HashMap<>();
    private static final HashSet<RecordedSound> effects = new HashSet<>();
    private static List<FlashbackSoundscape.Sound> desired = List.of();
    private static ClientLevel level;
    private static boolean paused;

    private ReplaySoundscape() {}

    public static boolean replaces(SoundInstance sound) {
        var server = Flashback.getReplayServer();
        if (server == null || server.getMetadata().recordedSoundOrigins == 0 || sound instanceof RecordedSound) return false;
        Origin origin = Origin.identify(sound);
        return origin != null && (server.getMetadata().recordedSoundOrigins & origin.bit()) != 0;
    }

    public static void accept(Minecraft mc, FlashbackSoundscape payload) {
        var server = Flashback.getReplayServer();
        if (server == null || mc.level == null || !mc.level.dimension().identifier().equals(payload.dimension())) return;
        if (level != mc.level) rebase(mc);
        int origins = server.getMetadata().recordedSoundOrigins;
        if (payload.ambience() != null) desired = payload.ambience().stream()
            .filter(sound -> (origins & sound.origin().bit()) != 0).toList();
        if (Flashback.EXPORT_JOB != null &&
            (!Flashback.EXPORT_JOB.getSettings().recordAudio() || Flashback.EXPORT_JOB.isPreparingSimulation())) return;
        var manager = mc.getSoundManager();
        for (var sound : payload.effects()) {
            if ((origins & sound.origin().bit()) == 0) continue;
            var instance = new RecordedSound(sound);
            if (manager.play(instance) == SoundEngine.PlayResult.STARTED) effects.add(instance);
        }
    }

    public static void tick(Minecraft mc) {
        var server = Flashback.getReplayServer();
        if (server == null || level != mc.level) {
            rebase(mc);
            return;
        }
        boolean shouldPause = Flashback.EXPORT_JOB == null ? server.replayPaused || !server.doClientRendering()
            : !Flashback.EXPORT_JOB.getSettings().recordAudio();
        if (!server.doClientRendering() && Flashback.EXPORT_JOB != null) return;
        if (shouldPause) {
            if (!paused) stop(mc);
            paused = true;
            return;
        }
        paused = false;
        var manager = mc.getSoundManager();
        effects.removeIf(sound -> !manager.isActive(sound));
        var retained = new HashSet<Integer>();
        for (var sound : desired) {
            retained.add(sound.channel());
            var current = playing.get(sound.channel());
            if (current != null && current.file.equals(sound.file())) {
                current.update(sound);
                continue;
            }
            if (current != null) manager.stop(current);
            var next = new Ambience(sound);
            if (manager.play(next) != SoundEngine.PlayResult.NOT_STARTED) {
                playing.put(sound.channel(), next);
            }
        }
        playing.entrySet().removeIf(entry -> {
            if (retained.contains(entry.getKey())) return false;
            manager.stop(entry.getValue());
            return true;
        });
    }

    public static void rebase(Minecraft mc) {
        stop(mc);
        level = mc.level;
        desired = List.of();
    }

    public static void stop(Minecraft mc) {
        var manager = mc.getSoundManager();
        for (var sound : playing.values()) manager.stop(sound);
        playing.clear();
        for (var sound : effects) manager.stop(sound);
        effects.clear();
    }

    private static class RecordedSound extends AbstractSoundInstance {
        final net.minecraft.resources.Identifier file;
        private final Sound resolved;

        RecordedSound(FlashbackSoundscape.Sound data) {
            super(data.event(), data.category(), SoundInstance.createUnseededRandom());
            this.file = data.file();
            this.resolved = new Sound(data.file(), ConstantFloat.of(1f), ConstantFloat.of(1f),
                1, Sound.Type.FILE, data.stream(), false, data.distance());
            this.relative = data.relative();
            this.looping = data.looping();
            this.attenuation = data.attenuation();
            this.update(data);
        }

        final void update(FlashbackSoundscape.Sound data) {
            this.x = data.x();
            this.y = data.y();
            this.z = data.z();
            this.volume = data.volume();
            this.pitch = data.pitch();
        }

        @Override
        public WeighedSoundEvents getOrResolve(SoundManager manager) {
            this.sound = this.resolved;
            var event = manager.getSoundEvent(this.getIdentifier());
            return this.soundEvent = event != null ? event : new WeighedSoundEvents(this.getIdentifier(), null);
        }
    }

    private static final class Ambience extends RecordedSound implements TickableSoundInstance {
        Ambience(FlashbackSoundscape.Sound data) { super(data); }

        @Override public boolean canStartSilent() { return true; }
        @Override public boolean isStopped() { return false; }
        @Override public void tick() {}
    }
}
