package com.moulberry.flashback.io;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.packet.FlashbackCameraState;
import com.moulberry.flashback.packet.FlashbackCameraModState;
import com.moulberry.flashback.playback.PlayableChunk;
import com.moulberry.flashback.visuals.RecordedPlayerAnimation;
import com.moulberry.flashback.visuals.RecordedEntityAnimation;
import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.NavigableMap;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.function.ToDoubleFunction;

/** A replay owns this index. The render thread selects a window without touching the playback cursor. */
public final class ReplayCameraTracks {
    private final NavigableMap<Integer, Path> paths = new TreeMap<>();
    private final NavigableMap<Integer, CompletableFuture<Window>> chunks = new TreeMap<>();
    private Integer windowStart;
    private Window window = Window.EMPTY;

    public ReplayCameraTracks(NavigableMap<Integer, PlayableChunk> chunks) {
        chunks.forEach((tick, chunk) -> paths.put(tick, chunk.path));
        if (!paths.isEmpty()) chunk(paths.firstKey());
    }

    public Window at(double time) {
        Integer start = paths.floorKey((int) Math.floor(time));
        if (start == null) return Window.EMPTY;
        if (start.equals(windowStart)) return window;

        Integer previous = paths.lowerKey(start);
        Integer next = paths.higherKey(start);
        var currentChunk = chunk(start);
        var previousChunk = chunk(previous);
        var nextChunk = chunk(next);
        var camera = new ArrayList<FlashbackCameraState.Sample>();
        var mods = new ArrayList<FlashbackCameraModState.Sample>();
        var animation = animationLists();
        Map<RecordedEntityAnimation.Key, List<RecordedEntityAnimation.Sample>> entities = new HashMap<>();
        for (var future : List.of(previousChunk, currentChunk, nextChunk)) {
            var track = future.join();
            camera.addAll(track.camera());
            mods.addAll(track.mods());
            for (int i = 0; i < animation.size(); i++) animation.get(i).addAll(track.playerAnimations().get(i));
            track.entityAnimations.forEach((key, samples) -> entities.computeIfAbsent(key, ignored -> new ArrayList<>()).addAll(samples));
        }
        chunks.keySet().removeIf(key -> !key.equals(start) && !key.equals(previous) && !key.equals(next));
        camera.sort(Comparator.comparingDouble(FlashbackCameraState.Sample::sampleTime));
        mods.sort(Comparator.comparingDouble(FlashbackCameraModState.Sample::sampleTime));
        for (var samples : animation) samples.sort(Comparator.comparingDouble(RecordedPlayerAnimation.Sample::time));
        entities.replaceAll((key, samples) -> samples.stream()
            .sorted(Comparator.comparingDouble(RecordedEntityAnimation.Sample::time)).toList());
        window = new Window(List.copyOf(camera), List.copyOf(mods), freeze(animation), Map.copyOf(entities));
        windowStart = start;
        chunk(next == null ? null : paths.higherKey(next));
        return window;
    }

    private CompletableFuture<Window> chunk(Integer start) {
        if (start == null) return CompletableFuture.completedFuture(Window.EMPTY);
        Path path = paths.get(start);
        return chunks.computeIfAbsent(start, key -> CompletableFuture.supplyAsync(() -> read(path, key)));
    }

    private static Window read(Path path, int start) {
        try {
            var bytes = Unpooled.wrappedBuffer(Files.readAllBytes(path));
            try {
                var camera = new ArrayList<FlashbackCameraState.Sample>();
                var mods = new ArrayList<FlashbackCameraModState.Sample>();
                var animation = animationLists();
                var samples = new ArrayList<RecordedEntityAnimation.Sample>();
                new ReplayReader(bytes, RegistryAccess.EMPTY).readCameraTracks(start, camera, mods, animation, samples);
                Map<RecordedEntityAnimation.Key, List<RecordedEntityAnimation.Sample>> entities = new HashMap<>();
                for (var sample : samples) entities.computeIfAbsent(sample.key(), ignored -> new ArrayList<>()).add(sample);
                entities.replaceAll((key, values) -> List.copyOf(values));
                return new Window(List.copyOf(camera), List.copyOf(mods), freeze(animation), Map.copyOf(entities));
            } finally {
                bytes.release();
            }
        } catch (IOException | RuntimeException e) {
            Flashback.LOGGER.warn("Could not index replay camera actions in {}", path.getFileName(), e);
            return Window.EMPTY;
        }
    }

    public static <T> int upperBound(List<T> samples, double time, ToDoubleFunction<T> timestamp) {
        int low = 0;
        int high = samples.size();
        while (low < high) {
            int mid = (low + high) >>> 1;
            if (timestamp.applyAsDouble(samples.get(mid)) <= time) low = mid + 1;
            else high = mid;
        }
        return low;
    }

    private static List<List<RecordedPlayerAnimation.Sample>> animationLists() {
        List<List<RecordedPlayerAnimation.Sample>> lists = new ArrayList<>();
        for (var ignored : RecordedPlayerAnimation.Track.values()) lists.add(new ArrayList<>());
        return lists;
    }

    private static List<List<RecordedPlayerAnimation.Sample>> freeze(List<List<RecordedPlayerAnimation.Sample>> lists) {
        return lists.stream().map(List::copyOf).toList();
    }

    public record Window(List<FlashbackCameraState.Sample> camera, List<FlashbackCameraModState.Sample> mods,
                         List<List<RecordedPlayerAnimation.Sample>> playerAnimations,
                         Map<RecordedEntityAnimation.Key, List<RecordedEntityAnimation.Sample>> entityAnimations) {
        public static final Window EMPTY = new Window(List.of(), List.of(), freeze(animationLists()), Map.of());
    }
}
