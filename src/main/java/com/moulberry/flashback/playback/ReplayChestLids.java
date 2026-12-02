package com.moulberry.flashback.playback;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.HashMap;
import java.util.Map;

/** Reconstructs vanilla's lid animation on the replay clock. */
final class ReplayChestLids {
    private record Transition(Block block, float start, boolean opening, int tick) {
        float openness(double time) {
            float elapsed = (float)Math.max(0, time - this.tick);
            return Mth.clamp(this.start + (this.opening ? 0.1f : -0.1f) * elapsed, 0f, 1f);
        }
    }

    private final Map<ResourceKey<Level>, Long2ObjectMap<Transition>> transitions = new HashMap<>();
    // The client only reads published copies. A seek can apply many events in one server tick.
    private volatile Map<ResourceKey<Level>, Long2ObjectMap<Transition>> rendered = Map.of();
    private boolean dirty;

    static boolean supports(Block block) {
        return block == Blocks.CHEST || block == Blocks.TRAPPED_CHEST || block == Blocks.ENDER_CHEST;
    }

    void clear() {
        if (!this.transitions.isEmpty()) {
            this.transitions.clear();
            this.dirty = true;
        }
    }

    void restore(ResourceKey<Level> dimension, BlockPos pos, Block block, float openness, boolean opening, int tick) {
        this.transitions.computeIfAbsent(dimension, ignored -> new Long2ObjectOpenHashMap<>())
            .put(pos.asLong(), new Transition(block, openness, opening, tick));
        this.dirty = true;
    }

    void onEvent(ResourceKey<Level> dimension, BlockPos pos, Block block, boolean opening, int tick) {
        var byPosition = this.transitions.get(dimension);
        var previous = byPosition == null ? null : byPosition.get(pos.asLong());
        if (previous == null || previous.block() != block) {
            if (opening) this.restore(dimension, pos, block, 0f, true, tick);
        } else if (opening != previous.opening()) {
            this.restore(dimension, pos, block, previous.openness(tick), opening, tick);
        }
    }

    void onBlockChanged(ResourceKey<Level> dimension, BlockPos pos, Block block) {
        var byPosition = this.transitions.get(dimension);
        if (byPosition == null) return;
        var previous = byPosition.get(pos.asLong());
        if (previous != null && previous.block() != block) {
            byPosition.remove(pos.asLong());
            this.dirty = true;
        }
    }

    void publish(int tick) {
        if (!this.dirty) return;
        var copy = new HashMap<ResourceKey<Level>, Long2ObjectMap<Transition>>();
        this.transitions.entrySet().removeIf(entry -> {
            var byPosition = entry.getValue();
            byPosition.values().removeIf(lid -> !lid.opening() && lid.openness(tick) == 0f);
            if (byPosition.isEmpty()) return true;
            copy.put(entry.getKey(), new Long2ObjectOpenHashMap<>(byPosition));
            return false;
        });
        this.rendered = Map.copyOf(copy);
        this.dirty = false;
    }

    float openness(ResourceKey<Level> dimension, BlockPos pos, Block block, double time) {
        var byPosition = this.rendered.get(dimension);
        var lid = byPosition == null ? null : byPosition.get(pos.asLong());
        return lid != null && lid.block() == block ? lid.openness(time) : 0f;
    }
}
