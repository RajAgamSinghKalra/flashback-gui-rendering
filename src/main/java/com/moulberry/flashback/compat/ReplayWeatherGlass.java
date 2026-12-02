package com.moulberry.flashback.compat;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.packet.FlashbackEnvironment;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.jetbrains.annotations.Nullable;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.InflaterInputStream;

/** Captures Weather Glass's client-only film state independently of the camera and shader. */
public final class ReplayWeatherGlass {
    private static final String PACKAGE = "com.duffopuffo.weatherglass.client.";
    private static final byte[] EMPTY = new byte[0];
    private static final @Nullable Native nativeApi = load();
    private static boolean rebuildCover;
    private static boolean warnedAboutSize;
    private static boolean warnedAboutRestore;

    private record Native(Fields cover, Fields sway, Fields fog, Fields face, Fields fogKey, Fields dust,
                          Fields window, Fields dustKey, Constructor<?> newFace, Constructor<?> newFogKey,
                          Constructor<?> newWindow, Constructor<?> newDustKey, Method dirty) {}

    private record Surface(BlockPos pos, Direction side) {
        void write(DataOutputStream out) throws IOException {
            out.writeLong(this.pos.asLong());
            out.writeByte(this.side.ordinal());
        }

        static Surface read(DataInputStream in) throws IOException {
            return new Surface(BlockPos.of(in.readLong()), Direction.values()[bounded(in.readUnsignedByte(), 0, 5)]);
        }
    }

    private record Face(Surface key, int mask, int slot, int lastBreath, float[] distances,
                        float[] clear, float[] breath, float[] cover) {}
    private record Window(Direction side, boolean red, Set<BlockPos> blocks, float dust, boolean shown,
                          int[] slots, Map<Surface, Integer> surfaces) {}

    public static byte[] capture() {
        var api = nativeApi;
        if (api == null) return EMPTY;
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            try (var out = new DataOutputStream(new DeflaterOutputStream(bytes))) {
                out.writeFloat(api.cover.value("cover", null));
                out.writeByte(api.cover.value("step", null));
                out.writeFloat(api.sway.value("amount", null));
                out.writeFloat(api.sway.value("phase", null));

                Map<?, ?> faces = api.fog.value("FACES", null);
                out.writeByte(api.fog.value("size", null));
                out.writeInt(faces.isEmpty() ? 0 : api.fog.value("ticks", null));
                out.writeByte(faces.size());
                for (var entry : faces.entrySet()) {
                    Object face = entry.getValue();
                    surface(api.fogKey, entry.getKey()).write(out);
                    out.writeByte(api.face.value("mask", face));
                    out.writeByte(api.face.value("slot", face));
                    out.writeInt(api.face.value("lastBreath", face));
                    writeArray(out, api.face.value("distances", face));
                    writeArray(out, api.face.value("clear", face));
                    writeArray(out, api.face.value("breath", face));
                    writeArray(out, api.face.value("cover", face));
                }

                List<?> windows = api.dust.value("WINDOWS_NOW", null);
                Map<?, ?> dustSlots = api.dust.value("SLOT_OF", null);
                Set<?> bare = api.dust.value("BARE", null);
                out.writeShort(windows.size());
                Object[] owners = api.dust.value("OWNER", null);
                Map<Object, List<Map.Entry<?, ?>>> surfaces = new HashMap<>();
                for (var slot : dustSlots.entrySet()) {
                    surfaces.computeIfAbsent(owners[(Integer)slot.getValue()], _ -> new ArrayList<>()).add(slot);
                }
                for (Object window : windows) {
                    out.writeByte(api.window.<Direction>value("side", window).ordinal());
                    out.writeBoolean(api.window.value("red", window));
                    out.writeFloat(api.window.value("dust", window));
                    out.writeBoolean(api.window.value("shown", window));
                    for (int slot : api.window.<int[]>value("slotOfMask", window)) out.writeByte(slot);
                    Set<BlockPos> blocks = api.window.value("blocks", window);
                    out.writeShort(blocks.size());
                    for (BlockPos pos : blocks) out.writeLong(pos.asLong());
                    var windowSurfaces = surfaces.getOrDefault(window, List.of());
                    out.writeShort(windowSurfaces.size());
                    for (var entry : windowSurfaces) {
                        surface(api.dustKey, entry.getKey()).write(out);
                        out.writeByte((Integer)entry.getValue());
                    }
                }
                out.writeShort(bare.size());
                for (Object key : bare) surface(api.dustKey, key).write(out);
            }
            if (bytes.size() <= FlashbackEnvironment.MAX_GLASS_BYTES) return bytes.toByteArray();
            if (!warnedAboutSize) {
                warnedAboutSize = true;
                Flashback.LOGGER.warn("Weather Glass state exceeded the replay packet limit");
            }
            return EMPTY;
        } catch (IOException | ReflectiveOperationException e) {
            throw new IllegalStateException("Could not encode the Weather Glass replay state", e);
        }
    }

    public static void restore(Minecraft client, byte[] bytes) {
        var api = nativeApi;
        if (api == null) return;
        try (var in = new DataInputStream(new InflaterInputStream(new ByteArrayInputStream(bytes)))) {
            float cover = in.readFloat();
            int step = bounded(in.readByte(), -1, 16);
            float amount = in.readFloat();
            float phase = in.readFloat();
            int size = bounded(in.readUnsignedByte(), 1, 64);
            int tick = in.readInt();
            int faceCount = bounded(in.readUnsignedByte(), 0, 24);
            var faces = new ArrayList<Face>(faceCount);
            for (int i = 0; i < faceCount; i++) {
                faces.add(new Face(Surface.read(in), in.readUnsignedByte(), bounded(in.readByte(), -1, 23), in.readInt(),
                    readArray(in, 64), readArray(in, size * size), readArray(in, size * size), readArray(in, size * size)));
            }
            int windowCount = bounded(in.readUnsignedShort(), 0, 128);
            var windows = new ArrayList<Window>(windowCount);
            for (int i = 0; i < windowCount; i++) {
                Direction side = Direction.values()[bounded(in.readUnsignedByte(), 0, 5)];
                boolean red = in.readBoolean();
                float dust = in.readFloat();
                boolean shown = in.readBoolean();
                int[] slots = new int[16];
                for (int mask = 0; mask < slots.length; mask++) slots[mask] = bounded(in.readByte(), -1, 63);
                int blockCount = bounded(in.readUnsignedShort(), 0, 64);
                var blocks = new HashSet<BlockPos>();
                for (int j = 0; j < blockCount; j++) blocks.add(BlockPos.of(in.readLong()));
                int surfaceCount = bounded(in.readUnsignedShort(), 0, 64);
                var surfaces = new HashMap<Surface, Integer>();
                for (int j = 0; j < surfaceCount; j++) surfaces.put(Surface.read(in), bounded(in.readUnsignedByte(), 0, 63));
                windows.add(new Window(side, red, blocks, dust, shown, slots, surfaces));
            }
            int bareCount = bounded(in.readUnsignedShort(), 0, 32768);
            var bare = new HashSet<Surface>();
            for (int i = 0; i < bareCount; i++) bare.add(Surface.read(in));
            if (in.read() != -1) throw new IOException("Unexpected Weather Glass data");

            rebuildCover |= api.cover.<Integer>value("step", null) != step;
            api.cover.set("cover", null, cover);
            api.cover.set("step", null, step);
            api.sway.set("amount", null, amount);
            api.sway.set("phase", null, phase);
            applyFog(api, client, size, tick, faces);
            applyDust(api, client, windows, bare);
        } catch (IOException | ReflectiveOperationException | RuntimeException e) {
            if (!warnedAboutRestore) {
                warnedAboutRestore = true;
                Flashback.LOGGER.warn("Could not restore the Weather Glass replay state", e);
            }
        }
    }

    public static boolean takeCoverRebuild() {
        boolean result = rebuildCover;
        rebuildCover = false;
        return result;
    }

    private static void applyFog(Native api, Minecraft client, int size, int tick, List<Face> recorded) throws ReflectiveOperationException {
        Map<Object, Object> faces = api.fog.value("FACES", null);
        Map<Object, Integer> slots = api.fog.value("SLOT_OF", null);
        var previous = new HashMap<>(slots);
        Object[] owners = api.fog.value("OWNER", null);
        boolean[] stale = api.fog.value("STALE", null);
        Arrays.fill(owners, null);
        Arrays.fill(stale, true);
        faces.clear();
        slots.clear();
        api.fog.set("size", null, size);
        api.fog.set("ticks", null, tick);
        api.fog.set("lastLevel", null, client.level);
        for (Face state : recorded) {
            Object key = api.newFogKey.newInstance(state.key.pos, state.key.side);
            Object face = api.newFace.newInstance(key, size, state.mask, state.distances);
            api.face.set("slot", face, state.slot);
            api.face.set("lastBreath", face, state.lastBreath);
            copy(state.clear, api.face.value("clear", face));
            copy(state.breath, api.face.value("breath", face));
            copy(state.cover, api.face.value("cover", face));
            faces.put(key, face);
            if (state.slot >= 0) {
                owners[state.slot] = face;
                slots.put(key, state.slot);
            }
        }
        dirtyChanged(api, client, api.fogKey, previous, slots);
    }

    private static void applyDust(Native api, Minecraft client, List<Window> recorded, Set<Surface> bare) throws ReflectiveOperationException {
        List<Object> windows = api.dust.value("WINDOWS_NOW", null);
        Map<Object, Integer> slots = api.dust.value("SLOT_OF", null);
        Set<Object> clean = api.dust.value("BARE", null);
        var previous = new HashMap<>(slots);
        for (Object key : clean) previous.put(key, -1);
        Object[] owners = api.dust.value("OWNER", null);
        int[] masks = api.dust.value("MASK_OF_SLOT", null);
        boolean[] stale = api.dust.value("STALE", null);
        windows.clear();
        slots.clear();
        clean.clear();
        Arrays.fill(owners, null);
        Arrays.fill(masks, -1);
        Arrays.fill(stale, true);
        api.dust.set("lastLevel", null, client.level);
        for (Window state : recorded) {
            Object window = api.newWindow.newInstance(state.side, state.red, state.blocks, state.dust);
            api.window.set("shown", window, state.shown);
            System.arraycopy(state.slots, 0, api.window.<int[]>value("slotOfMask", window), 0, state.slots.length);
            windows.add(window);
            for (int mask = 0; mask < state.slots.length; mask++) {
                int slot = state.slots[mask];
                if (slot >= 0) {
                    owners[slot] = window;
                    masks[slot] = mask;
                }
            }
            for (var entry : state.surfaces.entrySet()) {
                slots.put(api.newDustKey.newInstance(entry.getKey().pos, entry.getKey().side), entry.getValue());
            }
        }
        var updated = new HashMap<>(slots);
        for (Surface key : bare) {
            Object nativeKey = api.newDustKey.newInstance(key.pos, key.side);
            clean.add(nativeKey);
            updated.put(nativeKey, -1);
        }
        dirtyChanged(api, client, api.dustKey, previous, updated);
    }

    private static void dirtyChanged(Native api, Minecraft client, Fields key, Map<Object, Integer> previous,
                                     Map<Object, Integer> updated) throws ReflectiveOperationException {
        var dirty = new HashSet<BlockPos>();
        for (var entry : updated.entrySet()) {
            if (!entry.getValue().equals(previous.remove(entry.getKey()))) dirty.add(key.value("pos", entry.getKey()));
        }
        for (Object removed : previous.keySet()) dirty.add(key.value("pos", removed));
        for (BlockPos pos : dirty) api.dirty.invoke(null, client, pos);
    }

    private static Surface surface(Fields type, Object key) throws IllegalAccessException {
        return new Surface(type.value("pos", key), type.value("side", key));
    }

    private static void writeArray(DataOutputStream out, float[] values) throws IOException {
        out.writeShort(values.length);
        for (float value : values) out.writeFloat(value);
    }

    private static float[] readArray(DataInputStream in, int max) throws IOException {
        float[] values = new float[bounded(in.readUnsignedShort(), 0, max)];
        for (int i = 0; i < values.length; i++) values[i] = in.readFloat();
        return values;
    }

    private static void copy(float[] source, float[] dest) {
        System.arraycopy(source, 0, dest, 0, source.length);
    }

    private static int bounded(int value, int min, int max) throws IOException {
        if (value < min || value > max) throw new IOException("Out-of-range Weather Glass value: " + value);
        return value;
    }

    private static @Nullable Native load() {
        if (!FabricLoader.getInstance().isModLoaded("weatherglass")) return null;
        try {
            var cover = new Fields("FogCover", "cover", "step");
            var sway = new Fields("WipeSway", "amount", "phase");
            var fog = new Fields("FogRuns", "FACES", "SLOT_OF", "OWNER", "STALE", "lastLevel", "size", "ticks");
            var face = new Fields("FogRuns$Face", "slot", "mask", "lastBreath", "distances", "clear", "breath", "cover");
            var fogKey = new Fields("FogRuns$Key", "pos", "side");
            var dust = new Fields("DustBrush", "WINDOWS_NOW", "SLOT_OF", "BARE", "OWNER", "MASK_OF_SLOT", "STALE", "lastLevel");
            var window = new Fields("DustBrush$Window", "side", "red", "blocks", "dust", "shown", "slotOfMask");
            var dustKey = new Fields("DustBrush$Key", "pos", "side");
            Method dirty = fog.type.getDeclaredMethod("dirty", Minecraft.class, BlockPos.class);
            dirty.setAccessible(true);
            return new Native(cover, sway, fog, face, fogKey, dust, window, dustKey,
                face.constructor(fogKey.type, int.class, int.class, float[].class), fogKey.constructor(BlockPos.class, Direction.class),
                window.constructor(Direction.class, boolean.class, Set.class, float.class), dustKey.constructor(BlockPos.class, Direction.class), dirty);
        } catch (ReflectiveOperationException | LinkageError e) {
            Flashback.LOGGER.warn("Could not bind the Weather Glass replay adapter", e);
            return null;
        }
    }

    private static final class Fields {
        private final Class<?> type;
        private final Map<String, Field> members = new HashMap<>();

        private Fields(String name, String... fields) throws ReflectiveOperationException {
            this.type = Class.forName(PACKAGE + name);
            for (String member : fields) {
                Field field = this.type.getDeclaredField(member);
                field.setAccessible(true);
                this.members.put(member, field);
            }
        }

        @SuppressWarnings("unchecked")
        private <T> T value(String name, Object owner) throws IllegalAccessException {
            return (T)this.members.get(name).get(owner);
        }

        private void set(String name, Object owner, Object value) throws IllegalAccessException {
            this.members.get(name).set(owner, value);
        }

        private Constructor<?> constructor(Class<?>... types) throws ReflectiveOperationException {
            Constructor<?> constructor = this.type.getDeclaredConstructor(types);
            constructor.setAccessible(true);
            return constructor;
        }
    }
}
