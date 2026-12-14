package com.moulberry.flashback.visuals;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.visuals.RecordedEntityAnimation.Sample;
import com.moulberry.flashback.visuals.RecordedEntityAnimation.Track;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;

import java.io.IOException;
import java.lang.reflect.Method;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class RecordedTravelerLantern {
    private static final String API = "io.github.profetgit.travelerslantern.client.";
    private static final int MAX_STACK_BYTES = 8192;
    private static final float[] EMPTY_BELT = {0};
    private static final @Nullable Native nativeApi = bind();
    private static final @Nullable LightBindings lightApi = bindLight();
    private static final Map<UUID, Cache> belts = new HashMap<>();
    private static @Nullable ClientLevel clientLevel;
    private static boolean failed;

    public record Belt(ItemStack worn, ItemStack visible, boolean extinguished) {}
    private record Cache(Sample sample, @Nullable Belt belt) {}
    private record Native(Method worn, Method visible, Method extinguished, Method bob, Method wearer) {}
    private record LightBindings(Field lit, Method level, Method radius, Method x, Method y, Method z) {}

    private RecordedTravelerLantern() {}

    public static void capture(Minecraft client) {
        if (Flashback.RECORDER == null || Flashback.isInReplay() || nativeApi == null || failed || client.level == null) return;
        for (var player : client.level.players()) {
            var id = player.getUUID();
            RecordedEnvironment.capture(Track.TRAVELER_BELT, id.getMostSignificantBits(), id.getLeastSignificantBits(),
                0.85, () -> encode(client.level, player));
        }
    }

    private static float @Nullable [] encode(ClientLevel level, LivingEntity entity) {
        try {
            var worn = (ItemStack)nativeApi.worn.invoke(null, entity);
            var visible = (ItemStack)nativeApi.visible.invoke(null, entity);
            boolean extinguished = (boolean)nativeApi.extinguished.invoke(null, entity);
            if (worn.isEmpty() && visible.isEmpty() && !extinguished) return EMPTY_BELT;
            var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(32, MAX_STACK_BYTES), level.registryAccess());
            try {
                buffer.writeBoolean(extinguished);
                ItemStack.OPTIONAL_STREAM_CODEC.encode(buffer, worn);
                ItemStack.OPTIONAL_STREAM_CODEC.encode(buffer, visible);
                return EnvironmentBytes.encode(ByteBufUtil.getBytes(buffer));
            } finally {
                buffer.release();
            }
        } catch (ReflectiveOperationException error) {
            disable(error);
            return null;
        } catch (RuntimeException | IOException error) {
            return null;
        }
    }

    public static @Nullable Belt belt(LivingEntity entity) {
        if (!Flashback.isInReplay() || nativeApi == null || failed) return null;
        var level = Minecraft.getInstance().level;
        if (level == null) return null;
        if (clientLevel != level) {
            clientLevel = level;
            belts.clear();
        }
        var uuid = entity.getUUID();
        var sample = RecordedEnvironment.sample(Track.TRAVELER_BELT, uuid.getMostSignificantBits(), uuid.getLeastSignificantBits(), 3);
        if (sample == null) return null;
        var cache = belts.get(uuid);
        if (cache == null || cache.sample != sample) {
            if (belts.size() >= 512) belts.clear();
            cache = new Cache(sample, decode(level, sample.values()));
            belts.put(uuid, cache);
        }
        return cache.belt;
    }

    private static @Nullable Belt decode(ClientLevel level, float[] values) {
        if (values.length == 1) return values[0] == 0 ? new Belt(ItemStack.EMPTY, ItemStack.EMPTY, false) : null;
        try {
            byte[] bytes = EnvironmentBytes.decode(values, MAX_STACK_BYTES);
            var buffer = new RegistryFriendlyByteBuf(Unpooled.wrappedBuffer(bytes), level.registryAccess());
            try {
                boolean extinguished = buffer.readBoolean();
                ItemStack worn = ItemStack.OPTIONAL_STREAM_CODEC.decode(buffer);
                ItemStack visible = ItemStack.OPTIONAL_STREAM_CODEC.decode(buffer);
                return buffer.isReadable() ? null : new Belt(worn, visible, extinguished);
            } finally {
                buffer.release();
            }
        } catch (RuntimeException | IOException error) {
            return null;
        }
    }

    public static void captureSwing(int id, Quaternionf rotation) {
        if (Flashback.RECORDER == null || Flashback.isInReplay() || nativeApi == null || failed) return;
        var entity = entity(id);
        if (entity == null) return;
        var uuid = entity.getUUID();
        RecordedEnvironment.capture(Track.TRAVELER_SWING, uuid.getMostSignificantBits(), uuid.getLeastSignificantBits(),
            0.31, () -> {
                try {
                    var values = new float[18];
                    values[0] = rotation.x;
                    values[1] = rotation.y;
                    values[2] = rotation.z;
                    values[3] = rotation.w;
                    writePosition(values, 4, (Vec3)nativeApi.bob.invoke(null, id));
                    writePosition(values, 11, (Vec3)nativeApi.wearer.invoke(null, id));
                    return values;
                } catch (ReflectiveOperationException error) {
                    disable(error);
                    return null;
                }
            });
    }

    private static void writePosition(float[] values, int i, @Nullable Vec3 pos) {
        if (pos == null) return;
        values[i] = 1;
        writeCoordinate(values, i + 1, pos.x);
        writeCoordinate(values, i + 3, pos.y);
        writeCoordinate(values, i + 5, pos.z);
    }

    private static void writeCoordinate(float[] values, int index, double pos) {
        values[index] = (float)pos;
        values[index + 1] = (float)(pos - values[index]);
    }

    private static @Nullable LivingEntity entity(int id) {
        var level = Minecraft.getInstance().level;
        return level != null && level.getEntity(id) instanceof LivingEntity actor ? actor : null;
    }

    private static float @Nullable [] swing(int id) {
        if (!Flashback.isInReplay()) return null;
        var entity = entity(id);
        if (entity == null) return null;
        var uuid = entity.getUUID();
        var sample = RecordedEnvironment.sample(Track.TRAVELER_SWING, uuid.getMostSignificantBits(),
            uuid.getLeastSignificantBits(), 3);
        return sample != null && sample.values().length == 18 ? sample.values() : null;
    }

    public static @Nullable Quaternionf rotation(int id) {
        var values = swing(id);
        if (values == null) return null;
        var rotation = new Quaternionf(values[0], values[1], values[2], values[3]);
        return rotation.lengthSquared() > 0.1f ? rotation.normalize() : null;
    }

    public static @Nullable Vec3 position(int id, boolean wearer) {
        var values = swing(id);
        int i = wearer ? 11 : 4;
        if (values == null || values[i] == 0f) return null;
        return new Vec3((double)values[i + 1] + values[i + 2], (double)values[i + 3] + values[i + 4],
            (double)values[i + 5] + values[i + 6]);
    }

    public static boolean active(Minecraft client) {
        if (!Flashback.isInReplay() || client.level == null) return false;
        var replay = Flashback.getReplayServer();
        return replay != null && client.level.getEntity(replay.getLocalPlayerId()) instanceof LivingEntity actor
            && belt(actor) != null;
    }

    public static void captureLight(Minecraft client) {
        if (Flashback.RECORDER == null || Flashback.isInReplay() || lightApi == null || failed || client.level == null) return;
        try {
            var lights = (Map<?, ?>)lightApi.lit.get(null);
            for (var player : client.level.players()) {
                var light = lights.get(player.getId());
                if (light == null) continue;
                var id = player.getUUID();
                RecordedEnvironment.capture(Track.TRAVELER_LIGHT, id.getMostSignificantBits(), id.getLeastSignificantBits(),
                    0.48, () -> encodeLight(light));
            }
        } catch (ReflectiveOperationException error) {
            disable(error);
        }
    }

    private static float @Nullable [] encodeLight(Object light) {
        try {
            var values = new float[8];
            values[0] = (float)lightApi.level.invoke(light);
            values[1] = (float)lightApi.radius.invoke(light);
            writeCoordinate(values, 2, (double)lightApi.x.invoke(light));
            writeCoordinate(values, 4, (double)lightApi.y.invoke(light));
            writeCoordinate(values, 6, (double)lightApi.z.invoke(light));
            return values;
        } catch (ReflectiveOperationException error) {
            disable(error);
            return null;
        }
    }

    private static float @Nullable [] lightSample(LivingEntity actor) {
        if (!Flashback.isInReplay()) return null;
        var id = actor.getUUID();
        var sample = RecordedEnvironment.sample(Track.TRAVELER_LIGHT, id.getMostSignificantBits(), id.getLeastSignificantBits(), 3);
        return sample == null ? null : sample.values();
    }

    public static float light(LivingEntity actor, int component, float nativeValue) {
        var sample = lightSample(actor);
        if (sample == null || sample.length < 2) return nativeValue;
        float recorded = sample[component];
        return recorded >= 0 && recorded <= (component == 0 ? 15 : 512) ? recorded : nativeValue;
    }

    public static @Nullable Vec3 lightCenter(LivingEntity actor) {
        var sample = lightSample(actor);
        if (sample == null || sample.length != 8) return null;
        return new Vec3((double)sample[2] + sample[3], (double)sample[4] + sample[5], (double)sample[6] + sample[7]);
    }

    public static boolean hasRecordedLightCenter(LivingEntity actor) {
        var sample = lightSample(actor);
        return sample != null && sample.length == 8;
    }

    private static @Nullable LightBindings bindLight() {
        if (nativeApi == null) return null;
        try {
            var type = Class.forName(API + "DynamicLight");
            var light = Class.forName(API + "DynamicLight$Lit");
            var lit = type.getDeclaredField("LIT");
            lit.setAccessible(true);
            return new LightBindings(lit, lightField(light, "level"), lightField(light, "radius"),
                lightField(light, "x"), lightField(light, "y"), lightField(light, "z"));
        } catch (ReflectiveOperationException | LinkageError error) {
            Flashback.LOGGER.warn("Could not bind Traveler's Lantern light levels", error);
            return null;
        }
    }

    private static Method lightField(Class<?> owner, String name) throws NoSuchMethodException {
        var method = owner.getDeclaredMethod(name);
        method.setAccessible(true);
        return method;
    }

    private static @Nullable Native bind() {
        if (!FabricLoader.getInstance().isModLoaded("travelers_lantern")) return null;
        try {
            var client = Class.forName(API + "BeltClient");
            var swing = Class.forName(API + "Swing");
            return new Native(client.getMethod("beltOf", LivingEntity.class), client.getMethod("lookOf", LivingEntity.class),
                client.getMethod("unlit", LivingEntity.class), swing.getMethod("bobOf", int.class), swing.getMethod("wearerOf", int.class));
        } catch (ReflectiveOperationException | LinkageError error) {
            disable(error);
            return null;
        }
    }

    private static void disable(Throwable error) {
        failed = true;
        Flashback.LOGGER.warn("Could not use recorded Traveler's Lantern state", error);
    }
}
