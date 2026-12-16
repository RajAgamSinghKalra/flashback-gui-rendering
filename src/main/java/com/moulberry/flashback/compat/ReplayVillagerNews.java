package com.moulberry.flashback.compat;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.io.ReplayCameraTracks;
import com.moulberry.flashback.visuals.CameraStateHandler;
import com.moulberry.flashback.visuals.RecordedEntityAnimation;
import com.moulberry.flashback.visuals.RecordedEntityAnimation.Sample;
import com.moulberry.flashback.visuals.RecordedEntityAnimation.Track;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.sounds.AudioStream;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public final class ReplayVillagerNews {
    public static final String MOD_ID = "villager-news-addon-port";
    private static final boolean LOADED = FabricLoader.getInstance().isModLoaded(MOD_ID);
    private static final long NANOS_PER_TICK = 50_000_000L;
    private static final Map<UUID, Sample> VISUAL = new HashMap<>();
    private static final Map<UUID, Sample> AUDIO = new HashMap<>();
    private static final Map<UUID, LiveEvent> LIVE = new HashMap<>();
    private static final ThreadLocal<Double> AUDIO_OFFSET = new ThreadLocal<>();
    private static @Nullable Long startTime;
    private static @Nullable ClientLevel lastLevel;
    private static @Nullable Object lastRecorder;
    private static double lastTime = Double.NaN;
    private static boolean audioEnabled;
    private static boolean unavailable;
    private static Access access;

    private ReplayVillagerNews() {}

    public static boolean managed() {
        var replay = Flashback.getReplayServer();
        return LOADED && !unavailable && replay != null && replay.getMetadata().immersedModTimeline;
    }

    public static long clock() {
        if (!managed()) return System.nanoTime();
        return startTime == null ? toNanos(CameraStateHandler.currentReplaySampleTime(0)) : startTime;
    }

    private static long toNanos(double ticks) {
        return Math.round(ticks * NANOS_PER_TICK);
    }

    /** Receives the same dialogue events as the addon's client, including interrupts. */
    public static void onDialogue(Object payload) {
        if (Flashback.isInReplay() || unavailable) return;
        try {
            var api = access();
            UUID actor = (UUID) api.actor.invoke(payload);
            String group = (String) api.group.invoke(payload);
            int variant = (int) api.variant.invoke(payload);
            int duration = (int) api.duration.invoke(payload);
            if (group.length() > 64 || duration < 0 || duration > 12000 || variant < 0 && !group.isEmpty()) return;
            if (group.isEmpty()) LIVE.remove(actor);
            else LIVE.put(actor, new LiveEvent(group, variant, duration, System.nanoTime()));
            if (Flashback.RECORDER != null) {
                RecordedEntityAnimation.capture(actor, Track.VILLAGER_NEWS, group, true, variant, duration, 0);
            }
        } catch (ReflectiveOperationException | LinkageError exception) {
            fail(exception);
        }
    }

    public static void update(Minecraft client) {
        if (!LOADED || unavailable) return;
        var replay = Flashback.getReplayServer();
        try {
            if (replay == null) {
                captureInitialDialogue(client);
                return;
            }
            if (!managed() || client.level == null) return;
            var api = access();
            double time = CameraStateHandler.currentReplaySampleTime(0);
            boolean reset = lastLevel != client.level || time + 0.001 < lastTime || time - lastTime > 5;
            if (reset) {
                api.clearAnimation.invoke(null);
                api.clearSubtitle.invoke(null);
                VISUAL.clear();
            }
            boolean audio = Flashback.EXPORT_JOB != null ? Flashback.EXPORT_JOB.getSettings().recordAudio() : !replay.replayPaused;
            if (reset || audioEnabled != audio || !audio && !AUDIO.isEmpty()) {
                api.clearSound.invoke(null, client);
                AUDIO.clear();
            }
            audioEnabled = audio;
            lastLevel = client.level;
            lastTime = time;
            var tracks = replay.getCameraTracks(time).entityAnimations();
            Map<UUID, Sample> active = new HashMap<>();
            for (var entry : tracks.entrySet()) {
                if (entry.getKey().track() != Track.VILLAGER_NEWS) continue;
                var samples = entry.getValue();
                int index = ReplayCameraTracks.upperBound(samples, time, Sample::time) - 1;
                if (index < 0) continue;
                var sample = samples.get(index);
                if (valid(sample) && !sample.variant().isEmpty() && time - begin(sample) <= sample.values()[1] + 30) {
                    active.put(entry.getKey().actor(), sample);
                }
            }
            for (var actor : VISUAL.keySet().toArray(UUID[]::new)) {
                if (active.containsKey(actor)) continue;
                Object stop = api.payload.newInstance(actor, "", 0, 0);
                api.startAnimation.invoke(null, stop);
                api.startSubtitle.invoke(null, stop);
                VISUAL.remove(actor);
            }
            for (var actor : AUDIO.keySet().toArray(UUID[]::new)) {
                if (active.containsKey(actor) && time - begin(active.get(actor)) < active.get(actor).values()[1]) continue;
                api.startSound.invoke(null, api.payload.newInstance(actor, "", 0, 0));
                AUDIO.remove(actor);
            }
            for (var item : active.entrySet()) {
                UUID actor = item.getKey();
                var sample = item.getValue();
                var prior = VISUAL.get(actor);
                var oldAudio = AUDIO.get(actor);
                boolean visualNew = prior == null || prior.time() != sample.time();
                boolean audioNew = audio && (oldAudio == null || oldAudio.time() != sample.time())
                    && time - begin(sample) < sample.values()[1] && client.level.getEntity(actor) != null;
                if (!visualNew && !audioNew) continue;

                Object payload = api.payload.newInstance(actor, sample.variant(), (int) sample.values()[0], (int) sample.values()[1]);
                if (visualNew) {
                    startTime = toNanos(begin(sample));
                    try {
                        api.startAnimation.invoke(null, payload);
                        api.startSubtitle.invoke(null, payload);
                        VISUAL.put(actor, sample);
                    } finally {
                        startTime = null;
                    }
                }
                if (audioNew) {
                    double offset = Math.max(0, (time - begin(sample)) / 20.0);
                    AUDIO_OFFSET.set(offset);
                    startTime = toNanos(begin(sample));
                    try {
                        api.startSound.invoke(null, payload);
                        AUDIO.put(actor, sample);
                    } finally {
                        AUDIO_OFFSET.remove();
                        startTime = null;
                    }
                }
            }
        } catch (ReflectiveOperationException | LinkageError exception) {
            fail(exception);
        }
    }

    private static void captureInitialDialogue(Minecraft client) {
        if (client.level != lastLevel) {
            VISUAL.clear();
            AUDIO.clear();
            if (lastLevel != null) LIVE.clear();
            lastLevel = client.level;
            lastTime = Double.NaN;
            lastRecorder = null;
        }
        long now = System.nanoTime();
        LIVE.values().removeIf(value -> now - value.started > (value.duration + 30L) * NANOS_PER_TICK);
        var recorder = Flashback.RECORDER;
        if (recorder != null && recorder != lastRecorder) {
            LIVE.forEach((actor, value) -> RecordedEntityAnimation.capture(actor, Track.VILLAGER_NEWS,
                value.group, true, value.variant, value.duration, (float) ((now - value.started) / (double) NANOS_PER_TICK)));
        }
        lastRecorder = recorder;
    }

    private static boolean valid(Sample sample) {
        return sample.values().length == 3 && sample.values()[0] >= 0 && sample.values()[0] <= 8192
            && sample.values()[1] > 0 && sample.values()[1] <= 12000 && sample.values()[2] >= 0
            && sample.values()[2] <= sample.values()[1] + 30;
    }

    private static double begin(Sample sample) {
        return sample.time() - sample.values()[2];
    }

    public static void audioDeviceReloaded() {
        AUDIO.clear();
    }

    /** Advance the addon's streaming decoder before OpenAL begins playing a line after a seek. */
    public static CompletableFuture<AudioStream> seekStream(CompletableFuture<AudioStream> stream) {
        var seconds = AUDIO_OFFSET.get();
        if (seconds == null || seconds <= 0.01) return stream;
        return stream.thenApply(audio -> {
            try {
                var format = audio.getFormat();
                int frame = format.getFrameSize();
                if (frame <= 0 || format.getFrameRate() <= 0) return audio;
                long bytes = (long) Math.floor(seconds * format.getFrameRate()) * frame;
                int batch = 32768 / frame * frame;
                if (batch == 0) return audio;
                while (bytes > 0) {
                    int consumed = audio.read((int) Math.min(bytes, batch)).remaining();
                    if (consumed == 0) break;
                    bytes -= consumed;
                }
                return audio;
            } catch (IOException error) {
                try {
                    audio.close();
                } catch (IOException close) {
                    error.addSuppressed(close);
                }
                throw new UncheckedIOException(error);
            }
        });
    }

    private static Access access() throws ReflectiveOperationException {
        if (access == null) access = new Access();
        return access;
    }

    private static void fail(Throwable error) {
        unavailable = true;
        Flashback.LOGGER.warn("Could not access Villager News replay state", error);
    }

    private record LiveEvent(String group, int variant, int duration, long started) {}

    private static final class Access {
        final Constructor<?> payload;
        final Method actor, group, variant, duration;
        final Method startAnimation, startSubtitle, startSound, clearAnimation, clearSubtitle, clearSound;

        Access() throws ReflectiveOperationException {
            var type = Class.forName("com.vnap.network.DialogueAnimationPayload");
            payload = type.getConstructor(UUID.class, String.class, int.class, int.class);
            actor = type.getMethod("entityId");
            group = type.getMethod("groupId");
            variant = type.getMethod("variantIndex");
            duration = type.getMethod("durationTicks");
            var animation = Class.forName("com.vnap.client.DialogueAnimationState");
            var subtitle = Class.forName("com.vnap.client.DialogueSubtitleState");
            var sound = Class.forName("com.vnap.client.DialogueSoundState");
            startAnimation = animation.getDeclaredMethod("start", type);
            startAnimation.setAccessible(true);
            clearAnimation = animation.getDeclaredMethod("clear");
            clearAnimation.setAccessible(true);
            startSubtitle = subtitle.getMethod("start", type);
            clearSubtitle = subtitle.getMethod("clear");
            startSound = sound.getMethod("start", type);
            clearSound = sound.getMethod("clear", Minecraft.class);
        }
    }
}
