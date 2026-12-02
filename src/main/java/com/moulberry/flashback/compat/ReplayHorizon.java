package com.moulberry.flashback.compat;

import com.moulberry.flashback.Flashback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

public final class ReplayHorizon {
    private static final boolean LOADED = FabricLoader.getInstance().isModLoaded("livinghorizon");
    private static final String TRACK = "fr.clixmods.livinghorizon.track.";
    private static boolean attempted;
    private static @Nullable NativeApi nativeApi;

    private record NativeApi(Object tracker, Object shared, Field tracked, Field players, Field offline, Field dressed,
                             Field lastMobs, Method active, Method full, Method look, Method mount, Method encodePlayers,
                             Method encodeOffline, Method encodeMobs, Constructor<?> payload, Method clear,
                             Object resting, Method clearResting, Object mobs, Method clearMobs) {}

    public static boolean loaded() {
        return LOADED;
    }

    public static void writeSnapshot(Consumer<CustomPacketPayload> accept) {
        try {
            NativeApi api = api();
            if (api == null || !(boolean)api.active.invoke(api.shared)) return;
            var appearances = (Map<?, ?>)api.dressed.get(api.shared);
            var players = fullPlayers(api, (Map<?, ?>)api.players.get(api.shared), appearances);
            var offline = fullPlayers(api, (Map<?, ?>)api.offline.get(api.shared), appearances);
            add(api, accept, (byte[])api.encodePlayers.invoke(null, players));
            for (Object message : (List<?>)api.encodeOffline.invoke(null, offline)) add(api, accept, (byte[])message);
            var mobs = api.lastMobs.get(api.shared);
            if (mobs != null) add(api, accept, (byte[])api.encodeMobs.invoke(null, mobs));
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            disable(e);
        }
    }

    private static List<Object> fullPlayers(NativeApi api, Map<?, ?> players, Map<?, ?> appearances) throws ReflectiveOperationException {
        List<Object> result = new ArrayList<>(players.size());
        for (var entry : players.entrySet()) {
            Object player = entry.getValue();
            Object appearance = appearances.get(entry.getKey());
            result.add(appearance == null ? player : api.full.invoke(player, api.mount.invoke(appearance), api.look.invoke(appearance)));
        }
        return result;
    }

    private static void add(NativeApi api, Consumer<CustomPacketPayload> accept, byte[] data) throws ReflectiveOperationException {
        if (data != null && data.length > 0) accept.accept((CustomPacketPayload)api.payload.newInstance((Object)data));
    }

    public static void resetPlayback() {
        try {
            NativeApi api = api();
            if (api == null) return;
            ((Map<?, ?>)api.tracked.get(api.tracker)).clear();
            api.clear.invoke(api.shared);
            api.clearResting.invoke(api.resting);
            api.clearMobs.invoke(api.mobs);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            disable(e);
        }
    }

    private static @Nullable NativeApi api() throws ReflectiveOperationException {
        if (!LOADED || attempted) return nativeApi;
        attempted = true;
        Class<?> trackerType = Class.forName(TRACK + "FarPlayerTracker");
        Object tracker = trackerType.getMethod("get").invoke(null);
        Object shared = trackerType.getMethod("shared").invoke(tracker);
        Object resting = trackerType.getMethod("resting").invoke(tracker);
        Object mobs = trackerType.getMethod("mobs").invoke(tracker);
        Class<?> sharedType = shared.getClass();
        Class<?> messages = Class.forName(TRACK + "PositionsMessage");
        Class<?> player = Class.forName(TRACK + "PositionsMessage$Player");
        Method mount = player.getMethod("mount");
        Method look = player.getMethod("look");
        var payload = Class.forName("fr.clixmods.livinghorizon.platform.Network$Payload").getDeclaredConstructor(byte[].class);
        payload.setAccessible(true);
        nativeApi = new NativeApi(tracker, shared, field(trackerType, "players"), field(sharedType, "players"),
            field(sharedType, "offline"), field(sharedType, "dressed"), field(sharedType, "lastMobs"), sharedType.getMethod("active"),
            player.getMethod("full", mount.getReturnType(), look.getReturnType()), look, mount, messages.getMethod("players", List.class),
            messages.getMethod("offline", List.class), messages.getMethod("mobs", Class.forName(TRACK + "PositionsMessage$Mobs")),
            payload, method(sharedType, "clear"), resting, method(resting.getClass(), "close"), mobs, method(mobs.getClass(), "close"));
        return nativeApi;
    }

    private static Field field(Class<?> owner, String name) throws NoSuchFieldException {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private static Method method(Class<?> owner, String name) throws NoSuchMethodException {
        Method method = owner.getDeclaredMethod(name);
        method.setAccessible(true);
        return method;
    }

    private static void disable(Throwable error) {
        nativeApi = null;
        Flashback.LOGGER.warn("Living Horizon replay checkpoint integration is unavailable", error);
    }
}
