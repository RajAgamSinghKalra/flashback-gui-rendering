package com.moulberry.flashback.compat;

import com.moulberry.flashback.Flashback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.decoration.ItemFrame;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.LinkedHashMap;
import java.util.function.Consumer;

public final class ReplayMapVolumes {
    private static final boolean LOADED = FabricLoader.getInstance().isModLoaded("maps3d");
    private static final long MAX_CACHE_BYTES = 96 * 1024 * 1024L;
    private static final LinkedHashMap<Integer, Volume> liveVolumes = new LinkedHashMap<>(16, 0.75f, true);
    private static long cachedBytes;
    private static boolean attempted;
    private static @Nullable NativeApi nativeApi;

    private record Volume(long revision, byte[] data) {}
    private record NativeApi(Constructor<?> volume, Constructor<?> settings, Class<?> frameSettings, Method enable3d,
                             Method startY, Method nonce, Method clear) {}

    public static boolean loaded() {
        return LOADED;
    }

    // Maps3D drops the compressed input once its mesh has built. Keep the most recent
    // input per map so a recording started in an already loaded room can snapshot it.
    public static void remember(int mapId, long revision, byte[] data) {
        if (Flashback.isInReplay() || data.length == 0 || data.length > MAX_CACHE_BYTES) return;
        Volume previous = liveVolumes.get(mapId);
        if (previous != null && previous.revision >= revision) return;
        liveVolumes.put(mapId, new Volume(revision, data.clone()));
        cachedBytes += data.length - (previous == null ? 0 : previous.data.length);
        while (cachedBytes > MAX_CACHE_BYTES) {
            cachedBytes -= liveVolumes.pollFirstEntry().getValue().data.length;
        }
    }

    public static void clearRecordingCache() {
        liveVolumes.clear();
        cachedBytes = 0;
    }

    public static void writeSnapshot(ClientLevel level, Consumer<CustomPacketPayload> accept) {
        try {
            NativeApi api = api();
            if (api == null) return;
            // A cached map can come into view later without the server resending its
            // volume, so carry warmed volumes even if their frames are off-screen.
            for (var entry : liveVolumes.entrySet()) {
                var volume = entry.getValue();
                accept.accept((CustomPacketPayload)api.volume.newInstance(entry.getKey(), volume.revision, volume.data));
            }
            for (var entity : level.entitiesForRendering()) {
                if (!(entity instanceof ItemFrame frame) || !api.frameSettings.isInstance(frame)) continue;
                var id = frame.getItem().get(DataComponents.MAP_ID);
                if (id == null) continue;
                accept.accept((CustomPacketPayload)api.settings.newInstance(frame.getId(), api.nonce.invoke(frame),
                    api.enable3d.invoke(frame), api.startY.invoke(frame)));
            }
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            disable(e);
        }
    }

    public static void resetPlayback() {
        try {
            NativeApi api = api();
            if (api != null) api.clear.invoke(null);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            disable(e);
        }
    }

    private static @Nullable NativeApi api() throws ReflectiveOperationException {
        if (!LOADED || attempted) return nativeApi;
        attempted = true;
        var settings = Class.forName("com.maps3d.map.FramedMapSettings");
        nativeApi = new NativeApi(
            Class.forName("com.maps3d.network.Map3DDataPayload").getConstructor(int.class, long.class, byte[].class),
            Class.forName("com.maps3d.network.SyncFramedMapSettingsPayload").getConstructor(int.class, long.class, boolean.class, int.class),
            settings, settings.getMethod("maps3d$isRendering3D"), settings.getMethod("maps3d$getStartY"),
            settings.getMethod("maps3d$getPlacementNonce"),
            Class.forName("com.maps3d.client.map.Map3DClientCache").getMethod("clear"));
        return nativeApi;
    }

    private static void disable(Throwable error) {
        nativeApi = null;
        Flashback.LOGGER.warn("3D Maps replay checkpoint integration is unavailable", error);
    }
}
