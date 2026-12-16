package com.moulberry.flashback.record;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.moulberry.flashback.FlashbackGson;
import com.moulberry.flashback.ui.UiOverlayManifest;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.List;
import java.util.ArrayList;
import java.util.TreeMap;
import java.util.UUID;

public class FlashbackMeta {

    public UUID replayIdentifier = UUID.randomUUID();
    public String name = "Unnamed";
    public String versionString = null;
    public String worldName = null;
    public String bobbyWorldName = null;
    public int dataVersion = 0;
    public int protocolVersion = 0;

    public TreeMap<Integer, ReplayMarker> replayMarkers = new TreeMap<>();

    public int totalTicks = -1;
    public LinkedHashMap<String, FlashbackChunkMeta> chunks = new LinkedHashMap<>();

    public LinkedHashMap<String, LinkedHashSet<String>> namespacesForRegistries = null;
    public LinkedHashMap<String, String> modVersions = null;
    // Ordered client resource packs; absent in recordings made before this field existed.
    public List<String> resourcePacks = null;
    // Null in old replays, empty if shaders were off when recording began.
    public @Nullable String irisShaderPack = null;
    public boolean immersedModTimeline;
    public @Nullable Boolean sprezBlockyTerrain;
    public @Nullable String voxyWorldId = null;
    public Set<Identifier> recordedParticleTypes = Set.of();
    public int recordedSoundOrigins;

    // WaveyCapes wind repeats every 3240 ms. Store only its phase, not a timestamp.
    public @Nullable Integer waveyCapeWindPhase = null;
    public @Nullable Long itemAtlasStartTick = null;
    public @Nullable Long blockAtlasStartTick = null;

    public Map<String, File> distantHorizonPaths = new HashMap<>();

    public UiOverlayManifest.Metadata uiOverlay = null;

    public JsonObject toJson() {
        JsonObject meta = new JsonObject();
        meta.addProperty("uuid", this.replayIdentifier.toString());
        meta.addProperty("name", this.name);

        if (this.versionString != null) {
            meta.addProperty("version_string", this.versionString);
        }
        if (this.worldName != null) {
            meta.addProperty("world_name", this.worldName);
        }
        if (this.dataVersion != 0) {
            meta.addProperty("data_version", this.dataVersion);
        }
        if (this.protocolVersion != 0) {
            meta.addProperty("protocol_version", this.protocolVersion);
        }
        if (this.bobbyWorldName != null) {
            meta.addProperty("bobby_world_name", this.bobbyWorldName);
        }

        if (this.uiOverlay != null) {
            meta.add("uiOverlay", this.uiOverlay.toJson());
        }

        if (this.resourcePacks != null) {
            JsonArray packs = new JsonArray();
            for (String pack : this.resourcePacks) packs.add(pack);
            meta.add("resourcePacks", packs);
        }
        if (this.irisShaderPack != null) {
            meta.addProperty("irisShaderPack", this.irisShaderPack);
        }
        if (this.immersedModTimeline) meta.addProperty("immersedModTimeline", true);
        if (this.sprezBlockyTerrain != null) meta.addProperty("sprezBlockyTerrain", this.sprezBlockyTerrain);
        if (this.voxyWorldId != null) {
            meta.addProperty("voxyWorldId", this.voxyWorldId);
        }

        if (this.waveyCapeWindPhase != null) {
            meta.addProperty("waveyCapeWindPhase", this.waveyCapeWindPhase);
        }
        if (!this.recordedParticleTypes.isEmpty()) {
            JsonArray types = new JsonArray();
            for (Identifier type : this.recordedParticleTypes) types.add(type.toString());
            meta.add("recordedParticleTypes", types);
        }
        if (itemAtlasStartTick != null) meta.addProperty("itemAtlasStartTick", itemAtlasStartTick);
        if (blockAtlasStartTick != null) meta.addProperty("blockAtlasStartTick", blockAtlasStartTick);
        if (recordedSoundOrigins != 0) meta.addProperty("recordedSoundOrigins", recordedSoundOrigins);

        if (this.totalTicks > 0) {
            meta.addProperty("total_ticks", this.totalTicks);
        }

        if (!this.replayMarkers.isEmpty()) {
            JsonObject jsonMarkers = new JsonObject();
            for (Map.Entry<Integer, ReplayMarker> entry : this.replayMarkers.entrySet()) {
                jsonMarkers.add(""+entry.getKey(), FlashbackGson.COMPRESSED.toJsonTree(entry.getValue()));
            }
            meta.add("markers", jsonMarkers);
        }

        // Distant horizons
        if (!this.distantHorizonPaths.isEmpty()) {
            JsonObject distantHorizonPaths = new JsonObject();
            for (Map.Entry<String, File> entry : this.distantHorizonPaths.entrySet()) {
                distantHorizonPaths.addProperty(entry.getKey(), entry.getValue().getPath());
            }
            meta.add("distantHorizonPaths", distantHorizonPaths);
        }

        // Namespaces
        if (this.namespacesForRegistries != null) {
            JsonObject registriesObj = new JsonObject();

            for (Map.Entry<String, LinkedHashSet<String>> entry : this.namespacesForRegistries.entrySet()) {
                JsonArray namespacesList = new JsonArray();

                for (String namespace : entry.getValue()) {
                    namespacesList.add(namespace);
                }

                registriesObj.add(entry.getKey(), namespacesList);
            }

            meta.add("customNamespacesForRegistries", registriesObj);
        }

        // Mod versions
        if (this.modVersions != null) {
            JsonObject modVersionsObj = new JsonObject();

            for (Map.Entry<String, String> entry : this.modVersions.entrySet()) {
                modVersionsObj.addProperty(entry.getKey(), entry.getValue());
            }

            meta.add("modVersions", modVersionsObj);
        }

        JsonObject chunksJson = new JsonObject();
        for (Map.Entry<String, FlashbackChunkMeta> entry : this.chunks.entrySet()) {
            chunksJson.add(entry.getKey(), entry.getValue().toJson());
        }
        meta.add("chunks", chunksJson);

        return meta;
    }

    @Nullable
    public static FlashbackMeta fromJson(JsonObject meta) {
        FlashbackMeta flashbackMeta = new FlashbackMeta();

        // UUID
        if (!meta.has("uuid")) {
            return null;
        }
        flashbackMeta.replayIdentifier = UUID.fromString(meta.get("uuid").getAsString());

        // Name
        if (!meta.has("name")) {
            return null;
        }
        flashbackMeta.name = meta.get("name").getAsString();

        if (meta.has("version_string")) {
            flashbackMeta.versionString = meta.get("version_string").getAsString();
        }
        if (meta.has("world_name")) {
            flashbackMeta.worldName = meta.get("world_name").getAsString();
        }
        if (meta.has("data_version")) {
            flashbackMeta.dataVersion = meta.get("data_version").getAsInt();
        }
        if (meta.has("protocol_version")) {
            flashbackMeta.protocolVersion = meta.get("protocol_version").getAsInt();
        }
        if (meta.has("bobby_world_name")) {
            flashbackMeta.bobbyWorldName = meta.get("bobby_world_name").getAsString();
        }
        if (meta.has("uiOverlay") && meta.get("uiOverlay").isJsonObject()) {
            flashbackMeta.uiOverlay = UiOverlayManifest.Metadata.fromJson(meta.getAsJsonObject("uiOverlay"));
        }

        if (meta.has("resourcePacks") && meta.get("resourcePacks").isJsonArray()) {
            List<String> packs = new ArrayList<>();
            for (JsonElement element : meta.getAsJsonArray("resourcePacks")) {
                if (!element.isJsonPrimitive() || !element.getAsJsonPrimitive().isString() || packs.size() >= 1024) {
                    packs = null;
                    break;
                }
                packs.add(element.getAsString());
            }
            flashbackMeta.resourcePacks = packs;
        }
        var shaderPack = meta.get("irisShaderPack");
        if (shaderPack != null && shaderPack.isJsonPrimitive() && shaderPack.getAsJsonPrimitive().isString()) {
            String name = shaderPack.getAsString();
            if (name.length() <= 256 && name.codePoints().noneMatch(Character::isISOControl)) {
                flashbackMeta.irisShaderPack = name;
            }
        }
        var terrainMode = meta.get("sprezBlockyTerrain");
        if (terrainMode != null && terrainMode.isJsonPrimitive() && terrainMode.getAsJsonPrimitive().isBoolean()) {
            flashbackMeta.sprezBlockyTerrain = terrainMode.getAsBoolean();
        }
        var modTimeline = meta.get("immersedModTimeline");
        flashbackMeta.immersedModTimeline = modTimeline != null && modTimeline.isJsonPrimitive()
            && modTimeline.getAsJsonPrimitive().isBoolean() && modTimeline.getAsBoolean();
        var voxyId = meta.get("voxyWorldId");
        if (voxyId != null && voxyId.isJsonPrimitive() && voxyId.getAsJsonPrimitive().isString()
                && com.moulberry.flashback.compat.ReplayVoxyStorage.isWorldId(voxyId.getAsString())) {
            flashbackMeta.voxyWorldId = voxyId.getAsString();
        }

        flashbackMeta.itemAtlasStartTick = readAtlasStartTick(meta, "itemAtlasStartTick");
        flashbackMeta.blockAtlasStartTick = readAtlasStartTick(meta, "blockAtlasStartTick");
        var soundOrigins = meta.get("recordedSoundOrigins");
        if (soundOrigins != null && soundOrigins.isJsonPrimitive() && soundOrigins.getAsJsonPrimitive().isNumber()) {
            flashbackMeta.recordedSoundOrigins = soundOrigins.getAsInt() &
                ((1 << com.moulberry.flashback.packet.FlashbackSoundscape.Origin.values().length) - 1);
        }
        if (meta.has("recordedParticleTypes") && meta.get("recordedParticleTypes").isJsonArray()) {
            var types = new LinkedHashSet<Identifier>();
            JsonArray entries = meta.getAsJsonArray("recordedParticleTypes");
            if (entries.size() <= 8192) {
                for (JsonElement entry : entries) {
                    if (entry.isJsonPrimitive() && entry.getAsJsonPrimitive().isString()) {
                        Identifier type = Identifier.tryParse(entry.getAsString());
                        if (type != null) types.add(type);
                    }
                }
                flashbackMeta.recordedParticleTypes = Set.copyOf(types);
            }
        }
        if (meta.has("waveyCapeWindPhase") && meta.get("waveyCapeWindPhase").isJsonPrimitive()) {
            try {
                int phase = meta.get("waveyCapeWindPhase").getAsInt();
                if (phase >= 0 && phase < 3240) flashbackMeta.waveyCapeWindPhase = phase;
            } catch (RuntimeException ignored) {}
        }

        // Total ticks
        if (meta.has("total_ticks")) {
            flashbackMeta.totalTicks = meta.get("total_ticks").getAsInt();
        }

        if (meta.has("markers")) {
            JsonObject markers = meta.getAsJsonObject("markers");
            for (Map.Entry<String, JsonElement> entry : markers.entrySet()) {
                try {
                    int tick = Integer.parseInt(entry.getKey());
                    flashbackMeta.replayMarkers.put(tick, FlashbackGson.COMPRESSED.fromJson(entry.getValue(), ReplayMarker.class));
                } catch (Exception ignored) {}
            }
        }

        // Distant horizons
        if (meta.has("distantHorizonPaths")) {
            JsonObject distantHorizonPaths = meta.getAsJsonObject("distantHorizonPaths");
            for (Map.Entry<String, JsonElement> entry : distantHorizonPaths.entrySet()) {
                flashbackMeta.distantHorizonPaths.put(entry.getKey(), new File(entry.getValue().getAsString()));
            }
        }

        // Namespaces
        if (meta.has("customNamespacesForRegistries")) {
            flashbackMeta.namespacesForRegistries = new LinkedHashMap<>();

            JsonObject registriesObj = meta.getAsJsonObject("customNamespacesForRegistries");

            for (String registryName : registriesObj.keySet()) {
                LinkedHashSet<String> namespaces = new LinkedHashSet<>();

                for (JsonElement jsonElement : registriesObj.get(registryName).getAsJsonArray()) {
                    namespaces.add(jsonElement.getAsString());
                }

                flashbackMeta.namespacesForRegistries.put(registryName, namespaces);
            }
        }

        // Mod versions
        if (meta.has("modVersions")) {
            flashbackMeta.modVersions = new LinkedHashMap<>();

            JsonObject modVersionsObj = meta.getAsJsonObject("modVersions");

            for (Map.Entry<String, JsonElement> entry : modVersionsObj.entrySet()) {
                String value = entry.getValue().getAsString();
                flashbackMeta.modVersions.put(entry.getKey(), value);
            }

            meta.add("modVersions", modVersionsObj);
        }

        // Chunks
        if (!meta.has("chunks")) {
            return null;
        }
        JsonObject chunksJson = meta.getAsJsonObject("chunks");
        for (Map.Entry<String, JsonElement> entry : chunksJson.entrySet()) {
            FlashbackChunkMeta chunkMeta = FlashbackChunkMeta.fromJson(entry.getValue().getAsJsonObject());
            if (chunkMeta == null) {
                return null;
            }
            flashbackMeta.chunks.put(entry.getKey(), chunkMeta);
        }

        return flashbackMeta;
    }

    private static @Nullable Long readAtlasStartTick(JsonObject meta, String key) {
        var value = meta.get(key);
        if (value == null || !value.isJsonPrimitive()) return null;
        try {
            return Math.clamp(value.getAsLong(), 0L, Integer.MAX_VALUE);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

}
