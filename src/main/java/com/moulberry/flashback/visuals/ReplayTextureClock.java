package com.moulberry.flashback.visuals;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.record.FlashbackMeta;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

public enum ReplayTextureClock {
    ITEMS, BLOCKS;

    private long liveTicks;

    public static @Nullable ReplayTextureClock forAtlas(Identifier location) {
        if (TextureAtlas.LOCATION_ITEMS.equals(location)) return ITEMS;
        if (TextureAtlas.LOCATION_BLOCKS.equals(location)) return BLOCKS;
        return null;
    }

    public static void updateReplayAtlases(Minecraft minecraft) {
        var replay = Flashback.getReplayServer();
        if (replay == null || minecraft.level == null || !replay.doClientRendering()) return;
        var atlasManager = minecraft.getAtlasManager();
        var metadata = replay.getMetadata();
        if (metadata.itemAtlasStartTick != null) atlasManager.getAtlasOrThrow(AtlasIds.ITEMS).cycleAnimationFrames();
        if (metadata.blockAtlasStartTick != null) atlasManager.getAtlasOrThrow(AtlasIds.BLOCKS).cycleAnimationFrames();
    }

    public @Nullable Long recordedStart(FlashbackMeta metadata) {
        return this == ITEMS ? metadata.itemAtlasStartTick : metadata.blockAtlasStartTick;
    }

    public long liveTicks() { return this.liveTicks; }

    public void advance() { this.liveTicks++; }

    public void reset() { this.liveTicks = 0L; }
}
