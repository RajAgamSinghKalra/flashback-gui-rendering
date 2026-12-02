package com.moulberry.flashback.sound;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.visuals.CameraStateHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

import java.io.IOException;
import java.util.LinkedHashMap;

public final class RecordedCinematicMusic {
    private static final LinkedHashMap<Identifier, FlashbackAudioBuffer> buffers = new LinkedHashMap<>(4, 0.75f, true);

    public static void apply(Minecraft minecraft) {
        var sample = CameraStateHandler.getRecordedSample(0f);
        var view = sample == null ? null : sample.renderedView();
        var presentation = view == null ? null : view.presentation();
        var music = presentation == null ? null : presentation.music();
        if (music == null || !(music.gain() > 0f) || !(music.seconds() >= 0f) || minecraft.level == null) return;

        var buffer = buffers.computeIfAbsent(music.path(), path -> load(minecraft, path));
        if (buffers.size() > 3) buffers.pollFirstEntry();
        if (buffer == FlashbackAudioBuffer.EMPTY || music.seconds() >= buffer.durationInSeconds()) return;

        FlashbackAudioManager.playAt(minecraft.getSoundManager().soundEngine, buffer, music.startTick(),
            music.seconds(), minecraft.level.tickRateManager().tickrate() / 20f, Math.min(1f, music.gain()));
    }

    public static void invalidate() {
        for (var buffer : buffers.values()) {
            if (buffer != FlashbackAudioBuffer.EMPTY) buffer.invalidate(true);
        }
        buffers.clear();
    }

    private static FlashbackAudioBuffer load(Minecraft minecraft, Identifier path) {
        var resource = minecraft.getResourceManager().getResource(path);
        if (resource.isEmpty()) {
            Flashback.LOGGER.warn("Recorded Ji AFK Cinematic soundtrack is missing: {}", path);
            return FlashbackAudioBuffer.EMPTY;
        }
        try {
            var buffer = FlashbackAudioBuffer.load(resource.get().open());
            if (buffer != null) return buffer;
            Flashback.LOGGER.warn("Unable to decode recorded cinematic soundtrack {}", path);
        } catch (IOException | RuntimeException e) {
            Flashback.LOGGER.warn("Unable to load recorded cinematic soundtrack {}", path, e);
        }
        return FlashbackAudioBuffer.EMPTY;
    }
}
