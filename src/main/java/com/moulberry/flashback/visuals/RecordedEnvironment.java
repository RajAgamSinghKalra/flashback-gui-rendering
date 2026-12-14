package com.moulberry.flashback.visuals;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.io.ReplayCameraTracks;
import com.moulberry.flashback.visuals.RecordedEntityAnimation.Key;
import com.moulberry.flashback.visuals.RecordedEntityAnimation.Sample;
import com.moulberry.flashback.visuals.RecordedEntityAnimation.Track;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;
import java.util.function.Supplier;

/** Stores independent environment samples in the optional visual track index. */
public final class RecordedEnvironment {
    private static final long WORLD = 0x464F4C4941474500L;

    private RecordedEnvironment() {}

    public static boolean active() {
        return Flashback.RECORDER != null || Flashback.isInReplay();
    }

    public static void capture(Track track, double interval, Supplier<float[]> snapshot) {
        capture(track, WORLD, 0, interval, snapshot);
    }

    public static void capture(Track track, long scope, long index, double interval, Supplier<float[]> snapshot) {
        var recorder = Flashback.RECORDER;
        if (recorder == null || Flashback.isInReplay()) return;
        var client = Minecraft.getInstance();
        if (client.level == null) return;
        capture(client.level, new Key(new UUID(scope, index), track), interval, snapshot);
    }

    private static void capture(ClientLevel level, Key key, double interval, Supplier<float[]> snapshot) {
        var recorder = Flashback.RECORDER;
        if (recorder == null) return;
        var variant = level.dimension().identifier().toString();
        var partial = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        var time = recorder.reserveEntityAnimationSample(key, partial, interval);
        if (!Double.isFinite(time)) return;
        var values = snapshot.get();
        if (values != null && RecordedEntityAnimation.valid(key.track(), variant, values)) {
            recorder.addEntityAnimationSample(new Sample(time, key, variant, values));
        }
    }

    public static @Nullable Sample sample(Track track, double maxAge) {
        return sample(track, WORLD, 0, maxAge);
    }

    public static @Nullable Sample sample(Track track, long scope, long index, double maxAge) {
        var level = Minecraft.getInstance().level;
        if (level == null || !Flashback.isInReplay()) return null;
        var time = CameraStateHandler.currentReplaySampleTime(0);
        var samples = RecordedEntityAnimation.samples(new Key(new UUID(scope, index), track), time);
        int next = ReplayCameraTracks.upperBound(samples, time, Sample::time);
        if (next == 0) return null;
        var sample = samples.get(next - 1);
        if (time - sample.time() > maxAge || !sample.variant().equals(level.dimension().identifier().toString())) return null;
        return sample;
    }
}
