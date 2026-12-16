package com.moulberry.flashback.compat;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.visuals.RecordedEntityAnimation.Track;
import com.moulberry.flashback.visuals.RecordedEnvironment;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;

import java.lang.reflect.Field;

public final class SprezReplayTerrain {
    private static final Identifier DIMENSION_TYPE = Identifier.fromNamespaceAndPath("terraintool", "overworld");
    private static final boolean LOADED = FabricLoader.getInstance().isModLoaded("terraintool");
    private static Field mode;
    private static boolean unavailable;

    private SprezReplayTerrain() {}

    public static boolean isSprezWorld(ClientLevel level) {
        return level != null && Level.OVERWORLD.equals(level.dimension()) && level.dimensionTypeRegistration().is(DIMENSION_TYPE);
    }

    public static @org.jetbrains.annotations.Nullable Boolean captureMode(Minecraft client) {
        if (!LOADED || unavailable || !isSprezWorld(client.level)) return null;
        try {
            return field().getBoolean(null);
        } catch (ReflectiveOperationException | LinkageError error) {
            fail(error);
            return null;
        }
    }

    public static void beforeFrame(Minecraft client) {
        if (!LOADED || unavailable || !RecordedEnvironment.active() || client.level == null) return;
        if (Flashback.isInReplay()) {
            restore(client);
        } else {
            Boolean blocky = captureMode(client);
            if (blocky != null) {
                RecordedEnvironment.capture(Track.SPREZ_TERRAIN_MODE, 10, () -> new float[] {blocky ? 1 : 0});
            }
        }
    }

    public static void restore(Minecraft client) {
        var replay = Flashback.getReplayServer();
        if (!LOADED || unavailable || replay == null || client.level == null || !client.level.dimension().equals(Level.OVERWORLD)) return;
        var sample = RecordedEnvironment.sample(Track.SPREZ_TERRAIN_MODE, 40);
        Boolean blocky = replay.getMetadata().sprezBlockyTerrain;
        if (sample != null && sample.values().length == 1) blocky = sample.values()[0] != 0;
        if (blocky == null) return;
        try {
            field().setBoolean(null, blocky);
        } catch (ReflectiveOperationException | LinkageError error) {
            fail(error);
        }
    }

    private static Field field() throws ReflectiveOperationException {
        if (mode == null) mode = Class.forName("dev.terraintool.block.SmoothGround").getField("blockyWorld");
        return mode;
    }

    private static void fail(Throwable error) {
        unavailable = true;
        Flashback.LOGGER.warn("Could not access Sprez terrain mode", error);
    }
}
