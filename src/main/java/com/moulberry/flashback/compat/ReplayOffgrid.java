package com.moulberry.flashback.compat;

import dev.tazer.offgrid.network.CellData;
import dev.tazer.offgrid.network.CellSync;
import dev.tazer.offgrid.network.ChunkSync;
import dev.tazer.offgrid.network.OffgridNetwork;
import dev.tazer.offgrid.network.OffgridPayload;
import dev.tazer.offgrid.network.OverlayData;
import dev.tazer.offgrid.platform.Services;
import dev.tazer.offgrid.world.BlockEntities;
import dev.tazer.offgrid.world.OffgridIndex;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

public final class ReplayOffgrid {
    private static final boolean LOADED = FabricLoader.getInstance().isModLoaded("offgrid");
    private final Map<ResourceKey<Level>, Long2ObjectOpenHashMap<Long2ObjectOpenHashMap<CellData>>> dimensions = new HashMap<>();

    public static boolean loaded() {
        return LOADED;
    }

    public static void writeSnapshot(ClientLevel level, Consumer<CustomPacketPayload> accept) {
        var index = OffgridIndex.of(level);
        if (index == null) return;
        for (var chunkEntry : index.getChunks().long2ObjectEntrySet()) {
            long pos = chunkEntry.getLongKey();
            var chunk = level.getChunkSource().getChunkNow(ChunkPos.getX(pos), ChunkPos.getZ(pos));
            if (chunk == null || Services.PLATFORM.getChunkData(chunk) != chunkEntry.getValue()) continue;
            var cells = new ArrayList<CellData>();
            for (var cellEntry : chunkEntry.getValue().getCells().long2ObjectEntrySet()) {
                var cell = cellEntry.getValue();
                var overlays = new ArrayList<OverlayData>(cell.overlays().size());
                for (var overlay : cell.overlays()) {
                    var entity = overlay.getBlockEntity();
                    var tag = entity == null ? overlay.getBlockEntityTag() : BlockEntities.updateTag(entity, level.registryAccess());
                    overlays.add(new OverlayData(overlay.getId(), overlay.getState(), overlay.getOffset(), tag == null ? null : tag.copy()));
                }
                cells.add(new CellData(cellEntry.getLongKey(), cell.offset(), List.copyOf(overlays)));
            }
            if (!cells.isEmpty()) accept.accept(OffgridNetwork.CHUNK.wrap(new ChunkSync(pos, List.copyOf(cells))));
        }
    }

    public void clear() {
        this.dimensions.clear();
    }

    public void onChunkData(ResourceKey<Level> dimension, long chunk) {
        var chunks = this.dimensions.get(dimension);
        if (chunks != null) chunks.remove(chunk);
    }

    public void accept(ResourceKey<Level> dimension, CustomPacketPayload payload) {
        if (!(payload instanceof OffgridPayload<?> offgrid)) return;
        if (offgrid.value() instanceof ChunkSync full) {
            var cells = new Long2ObjectOpenHashMap<CellData>(full.cells().size());
            for (var cell : full.cells()) cells.put(cell.pos(), cell);
            var chunks = this.dimensions.computeIfAbsent(dimension, ignored -> new Long2ObjectOpenHashMap<>());
            if (cells.isEmpty()) chunks.remove(full.chunk());
            else chunks.put(full.chunk(), cells);
        } else if (offgrid.value() instanceof CellSync update) {
            var cell = update.cell();
            long chunk = ChunkPos.containing(BlockPos.of(cell.pos())).pack();
            var chunks = this.dimensions.computeIfAbsent(dimension, ignored -> new Long2ObjectOpenHashMap<>());
            if (cell.offset() == null && cell.overlays().isEmpty()) {
                var cells = chunks.get(chunk);
                if (cells != null) {
                    cells.remove(cell.pos());
                    if (cells.isEmpty()) chunks.remove(chunk);
                }
            } else {
                chunks.computeIfAbsent(chunk, ignored -> new Long2ObjectOpenHashMap<>()).put(cell.pos(), cell);
            }
        }
    }

    public void sendChunk(ServerGamePacketListenerImpl listener, ServerLevel level, LevelChunk chunk) {
        long pos = chunk.getPos().pack();
        var chunks = this.dimensions.get(level.dimension());
        var cells = chunks == null ? null : chunks.get(pos);
        var payload = OffgridNetwork.CHUNK.wrap(new ChunkSync(pos, cells == null ? List.of() : List.copyOf(cells.values())));
        listener.send(new ClientboundCustomPayloadPacket(payload));
    }
}
