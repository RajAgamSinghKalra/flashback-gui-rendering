package com.moulberry.flashback.io;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.playback.ReplayServer;
import com.moulberry.flashback.action.Action;
import com.moulberry.flashback.action.ActionRegistry;
import com.moulberry.flashback.action.ActionCameraState;
import com.moulberry.flashback.action.ActionCameraModState;
import com.moulberry.flashback.action.ActionPlayerAnimation;
import com.moulberry.flashback.action.ActionEntityAnimation;
import com.moulberry.flashback.visuals.RecordedPlayerAnimation;
import com.moulberry.flashback.visuals.RecordedEntityAnimation;
import com.moulberry.flashback.action.ActionNextTick;
import com.moulberry.flashback.packet.FlashbackCameraState;
import com.moulberry.flashback.packet.FlashbackCameraModState;
import io.netty.buffer.ByteBuf;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.Identifier;
import java.util.List;

public class ReplayReader {

    private final FriendlyByteBuf friendlyByteBuf;
    private final int replaySnapshotOffset;
    private final int replayActionsOffset;
    private RegistryAccess registryAccess;
    private Identifier lastActionName = null;
    private final Int2ObjectMap<Action> actions = new Int2ObjectOpenHashMap<>();
    private final Int2ObjectMap<Identifier> ignoredActions = new Int2ObjectOpenHashMap<>();

    public ReplayReader(ByteBuf byteBuf, RegistryAccess registryAccess) {
        this.friendlyByteBuf = new FriendlyByteBuf(byteBuf);
        this.registryAccess = registryAccess;

        int magic = this.friendlyByteBuf.readInt();
        if (magic != Flashback.MAGIC) {
            throw new RuntimeException("Invalid magic");
        }

        int actions = this.friendlyByteBuf.readVarInt();
        for (int i = 0; i < actions; i++) {
            Identifier actionName = this.friendlyByteBuf.readIdentifier();
            Action action = ActionRegistry.getAction(actionName);

            if (action == null) {
                if (actionName.getPath().endsWith("optional")) {
                    this.ignoredActions.put(i, actionName);
                } else {
                    throw new RuntimeException("Missing action: " + actionName);
                }
            } else {
                this.actions.put(i, action);
            }
        }

        int snapshotSize = this.friendlyByteBuf.readInt();
        if (snapshotSize < 0) {
            throw new RuntimeException("Invalid snapshot size: " + snapshotSize + " (0x" + Integer.toHexString(snapshotSize) + ")");
        }
        this.replaySnapshotOffset = this.friendlyByteBuf.readerIndex();
        this.friendlyByteBuf.skipBytes(snapshotSize);
        this.replayActionsOffset = this.friendlyByteBuf.readerIndex();
    }

    public void changeRegistryAccess(RegistryAccess registryAccess) {
        this.registryAccess = registryAccess;
    }

    public boolean isAtStart() {
        return this.friendlyByteBuf.readerIndex() <= this.replayActionsOffset;
    }

    public void readCameraTracks(int chunkStart, List<FlashbackCameraState.Sample> camera,
                                 List<FlashbackCameraModState.Sample> mods,
                                 List<List<RecordedPlayerAnimation.Sample>> animation,
                                 List<RecordedEntityAnimation.Sample> entityAnimations) {
        FriendlyByteBuf cursor = new FriendlyByteBuf(this.friendlyByteBuf.duplicate());
        cursor.readerIndex(this.replayActionsOffset);
        int tick = chunkStart;
        while (cursor.isReadable()) {
            Action action = this.actions.get(cursor.readVarInt());
            int size = cursor.readInt();
            ByteBuf bytes = cursor.readSlice(size);
            if (action == ActionNextTick.INSTANCE) {
                tick++;
            } else if (action == ActionCameraState.INSTANCE) {
                var packet = FlashbackCameraState.STREAM_CODEC.decode(new FriendlyByteBuf(bytes));
                for (var sample : packet.samples()) {
                    double time = Double.isFinite(sample.sampleTime()) ? sample.sampleTime() : tick + sample.partialTick();
                    if (packet.version() < 3) time += 1.0;
                    if (Double.isFinite(time)) camera.add(sample.atTime(time, sample.partialTick()));
                }
            } else if (action == ActionPlayerAnimation.INSTANCE) {
                var animationBuffer = new FriendlyByteBuf(bytes);
                while (animationBuffer.isReadable()) {
                    var sample = RecordedPlayerAnimation.Sample.read(animationBuffer);
                    boolean finite = Double.isFinite(sample.time());
                    for (float value : sample.values()) finite &= Float.isFinite(value);
                    if (finite) animation.get(sample.track().ordinal()).add(sample);
                }
            } else if (action == ActionEntityAnimation.INSTANCE) {
                var animationBuffer = new FriendlyByteBuf(bytes);
                try {
                    while (animationBuffer.isReadable()) {
                        var sample = RecordedEntityAnimation.Sample.read(animationBuffer);
                        if (sample != null) entityAnimations.add(sample);
                    }
                } catch (RuntimeException error) {
                    Flashback.LOGGER.warn("Could not read entity animation samples at replay tick {}", tick, error);
                }
            } else if (action == ActionCameraModState.INSTANCE) {
                var packet = FlashbackCameraModState.STREAM_CODEC.decode(new FriendlyByteBuf(bytes));
                for (var sample : packet.samples()) {
                    double time = sample.sampleTime() + (packet.version() < 2 ? 1.0 : 0.0);
                    if (Double.isFinite(time)) {
                        mods.add(new FlashbackCameraModState.Sample(time, sample.entityUuid(), sample.compatibilityFlags(),
                            sample.doABarrelRollRolling(), sample.doABarrelRollRoll(), sample.doABarrelRollPrevRoll()));
                    }
                }
            }
        }
    }

    public void resetToStart() {
        this.friendlyByteBuf.readerIndex(this.replayActionsOffset);
    }

    public void handleSnapshot(ReplayServer replayServer) {
        this.friendlyByteBuf.readerIndex(this.replaySnapshotOffset);

        replayServer.isProcessingSnapshot = true;
        replayServer.customPacketsInSnapshot.clear();
        replayServer.offgrid.clear();

        while (this.friendlyByteBuf.readerIndex() < this.replayActionsOffset) {
            int id = this.friendlyByteBuf.readVarInt();
            Action action = this.actions.get(id);
            if (action == null) {
                if (this.ignoredActions.containsKey(id)) {
                    this.lastActionName = this.ignoredActions.get(id);
                    int size = this.friendlyByteBuf.readInt();
                    this.friendlyByteBuf.skipBytes(size);
                    continue;
                }
                throw new RuntimeException("Unknown action id: " + id + ". Last action was " + this.lastActionName);
            }
            this.lastActionName = action.name();

            int size = this.friendlyByteBuf.readInt();
            ByteBuf slice = this.friendlyByteBuf.readSlice(size);
            RegistryFriendlyByteBuf registryFriendlyByteBuf = new RegistryFriendlyByteBuf(slice, this.registryAccess);
            action.handle(replayServer, registryFriendlyByteBuf);

            if (slice.readerIndex() < slice.writerIndex()) {
                throw new RuntimeException("Action " + this.lastActionName + " failed to fully read. Had " + slice.writerIndex() + " bytes available, only read " + slice.readerIndex());
            }
        }

        replayServer.isProcessingSnapshot = false;
    }

    public boolean handleNextAction(ReplayServer replayServer) {
        if (this.friendlyByteBuf.readerIndex() >= this.friendlyByteBuf.writerIndex()) {
            return false;
        }
        if (this.friendlyByteBuf.readerIndex() < this.replayActionsOffset) {
            this.friendlyByteBuf.readerIndex(this.replayActionsOffset);
        }

        int id = this.friendlyByteBuf.readVarInt();
        Action action = this.actions.get(id);
        if (action == null) {
            if (this.ignoredActions.containsKey(id)) {
                this.lastActionName = this.ignoredActions.get(id);
                int size = this.friendlyByteBuf.readInt();
                this.friendlyByteBuf.skipBytes(size);
                return true;
            }
            throw new RuntimeException("Unknown action id: " + id + ". Last action was " + this.lastActionName);
        }
        this.lastActionName = action.name();

        int size = this.friendlyByteBuf.readInt();
        ByteBuf slice = this.friendlyByteBuf.readSlice(size);
        RegistryFriendlyByteBuf registryFriendlyByteBuf = new RegistryFriendlyByteBuf(slice, this.registryAccess);
        action.handle(replayServer, registryFriendlyByteBuf);

        if (slice.readerIndex() < slice.writerIndex()) {
            throw new RuntimeException("Action " + this.lastActionName + " failed to fully read. Had " + slice.writerIndex() + " bytes available, only read " + slice.readerIndex());
        }

        return true;
    }

}
