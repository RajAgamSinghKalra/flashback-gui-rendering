package com.moulberry.flashback.record;

import com.google.common.collect.ImmutableMultimap;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.datafixers.util.Pair;
import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.IgnoredCustomPayloads;
import com.moulberry.flashback.ModListHelper;
import com.moulberry.flashback.IrisShaderCompatibility;
import com.moulberry.flashback.PacketHelper;
import com.moulberry.flashback.RegistryMetaHelper;
import com.moulberry.flashback.action.*;
import com.moulberry.flashback.compat.BobbyUtil;
import com.moulberry.flashback.compat.CameraModCompatibility;
import com.moulberry.flashback.compat.CinematicCameraState;
import com.moulberry.flashback.compat.CameraUnboundReplay;
import com.moulberry.flashback.compat.CinematicFocusState;
import com.moulberry.flashback.compat.CinematicMusicState;
import com.moulberry.flashback.compat.ShoulderCrosshairState;
import com.moulberry.flashback.compat.ShoulderCameraOpacity;
import com.moulberry.flashback.compat.ZoomCameraState;
import com.moulberry.flashback.packet.CameraPresentation;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import com.moulberry.flashback.compat.DistantHorizonsSupport;
import com.moulberry.flashback.ext.ClientClockManagerExt;
import com.moulberry.flashback.io.AsyncReplaySaver;
import com.moulberry.flashback.io.ReplayWriter;
import com.moulberry.flashback.mixin.compat.bobby.FakeChunkManagerAccessor;
import com.moulberry.flashback.packet.FlashbackAccurateEntityPosition;
import com.moulberry.flashback.packet.FlashbackCameraModState;
import com.moulberry.flashback.packet.FlashbackCameraState;
import com.moulberry.flashback.ui.UiOverlayCapture;
import com.moulberry.flashback.ui.UiOverlayRecorder;
import com.moulberry.flashback.visuals.CameraStateHandler;
import com.moulberry.flashback.action.ActionPlayerAnimation;
import com.moulberry.flashback.action.ActionEntityAnimation;
import com.moulberry.flashback.action.ActionChestLidSnapshot;
import com.moulberry.flashback.compat.ReplayHorizon;
import com.moulberry.flashback.compat.ReplayEnvironment;
import com.moulberry.flashback.packet.FlashbackEnvironment;
import com.moulberry.flashback.compat.ReplayMapVolumes;
import com.moulberry.flashback.packet.FlashbackResetWorldOverlays;
import com.moulberry.flashback.playback.ReplayServer;
import com.moulberry.flashback.visuals.RecordedPlayerAnimation;
import com.moulberry.flashback.visuals.RecordedEntityAnimation;
import io.netty.buffer.ByteBuf;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.fabricmc.fabric.api.networking.v1.context.PacketContext;
import net.fabricmc.fabric.api.networking.v1.context.PacketContextProvider;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.SharedConstants;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.BossHealthOverlay;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.multiplayer.ClientChunkCache;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.server.ServerPackManager;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.*;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.ClientboundResourcePackPopPacket;
import net.minecraft.network.protocol.common.ClientboundResourcePackPushPacket;
import net.minecraft.network.protocol.common.ClientboundUpdateTagsPacket;
import net.minecraft.network.protocol.configuration.ClientConfigurationPacketListener;
import net.minecraft.network.protocol.configuration.ClientboundRegistryDataPacket;
import net.minecraft.network.protocol.configuration.ClientboundUpdateEnabledFeaturesPacket;
import net.minecraft.network.protocol.configuration.ConfigurationProtocols;
import net.minecraft.network.protocol.game.*;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.RegistryLayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagNetworkSerialization;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.ChestLidController;
import net.minecraft.world.level.block.entity.EnderChestBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.saveddata.maps.MapDecoration;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.*;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.lang.ref.WeakReference;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.ForkJoinTask;
import java.util.concurrent.atomic.AtomicReferenceArray;
import java.util.function.Consumer;

public class Recorder {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    public static final int CHUNK_LENGTH_SECONDS = 5 * 60;
    private static final int CHUNK_ANIMATION_BYTES = 24 * 1024 * 1024;
    private int animationBytesInChunk;

    private final AsyncReplaySaver asyncReplaySaver;
    private final @Nullable UiOverlayRecorder uiOverlayRecorder;
    private final StreamCodec<ByteBuf, Packet<? super ClientConfigurationPacketListener>> configurationPacketCodec;
    private StreamCodec<ByteBuf, Packet<? super ClientGamePacketListener>> gamePacketCodec;

    private int writtenTicksInChunk = 0;
    private int writtenTicks = 0;
    private final FlashbackMeta metadata = new FlashbackMeta();
    private final ParticleCapture particleCapture = new ParticleCapture();
    private final SoundscapeCapture soundscape = new SoundscapeCapture();
    private boolean hasTakenScreenshot = false;
    private NativeImage finishedScreenshot = null;

    private record PacketWithPhase(Packet<?> packet, ConnectionProtocol phase){}
    private final Queue<PacketWithPhase> pendingPackets = new ConcurrentLinkedQueue<>();
    private @Nullable FlashbackEnvironment lastEnvironment;

    private record Position(double x, double y, double z, float yaw, float pitch, float headYRot, boolean onGround) {
        public Position {
            yaw = Mth.wrapDegrees(yaw);
            pitch = Mth.wrapDegrees(pitch);
            headYRot = Mth.wrapDegrees(headYRot);
        }
    }
    private final WeakHashMap<Entity, Position> lastPositions = new WeakHashMap<>();

    // Local player data
    private WeakReference<LocalPlayer> lastLocalPlayer = null;
    private final List<Object> lastPlayerEntityMeta = new ArrayList<>();
    private final Map<EquipmentSlot, ItemStack> lastPlayerEquipment = new EnumMap<>(EquipmentSlot.class);
    private final ItemStack[] lastHotbarItems = new ItemStack[9];
    private BlockPos lastDestroyPos = null;
    private int lastDestroyProgress = -1;
    private int lastSelectedSlot = -1;
    private float lastExperienceProgress = -1;
    private int lastTotalExperience = -1;
    private int lastExperienceLevel = -1;
    private int lastFoodLevel = -1;
    private float lastSaturationLevel = -1;
    private boolean wasSwinging = false;
    private int lastSwingTime = -1;

    private long lastRtcEpochMilli = 0;
    private boolean forceRtcSync = true;

    private boolean isConfiguring = false;
    private boolean finishedConfiguration = false;
    private boolean finishedPausing = false;
    private ResourceKey<Level> lastDimensionType = null;

    private volatile boolean needsInitialSnapshot = true;
    private volatile boolean closeForWriting = false;
    private volatile boolean isPaused = false;
    private volatile boolean wasPaused = false;
    private volatile boolean skippedPacketDueToWaitingForWrite = false;

    public Recorder(RegistryAccess registryAccess) {
        this.asyncReplaySaver = new AsyncReplaySaver(registryAccess);
        this.uiOverlayRecorder = shouldCreateUiOverlayRecorder() ? new UiOverlayRecorder(this.asyncReplaySaver.recordFolder()) : null;
        logUiOverlayRecorderState(this.uiOverlayRecorder != null);
        this.configurationPacketCodec = ConfigurationProtocols.CLIENTBOUND.codec();
        this.gamePacketCodec = GameProtocols.CLIENTBOUND_TEMPLATE.bind(RegistryFriendlyByteBuf.decorator(registryAccess)).codec();

        this.metadata.dataVersion = SharedConstants.getCurrentVersion().dataVersion().version();
        this.metadata.protocolVersion = SharedConstants.getProtocolVersion();
        this.metadata.versionString = FabricLoader.getInstance().getRawGameVersion();

        if (Flashback.isBobbyLoaded) {
            try {
                String bobbyWorldName = FakeChunkManagerAccessor.getCurrentWorldOrServerName(Minecraft.getInstance().getConnection());
                this.metadata.bobbyWorldName = bobbyWorldName;
            } catch (Throwable t) {}
        }

        if (Flashback.supportsDistantHorizons) {
            this.metadata.distantHorizonPaths.putAll(DistantHorizonsSupport.getDimensionPaths());
        }

        this.metadata.namespacesForRegistries = RegistryMetaHelper.calculateNamespacesForRegistries();
        this.metadata.modVersions = ModListHelper.calculateModList();
        this.metadata.resourcePacks = new java.util.ArrayList<>(Minecraft.getInstance().getResourcePackRepository().getSelectedIds());
        this.metadata.irisShaderPack = com.moulberry.flashback.IrisShaderCompatibility.captureShaderPackName();
        this.metadata.immersedModTimeline = true;
        this.metadata.sprezBlockyTerrain = com.moulberry.flashback.compat.SprezReplayTerrain.captureMode(Minecraft.getInstance());
        this.metadata.voxyWorldId = com.moulberry.flashback.compat.ReplayVoxyStorage.captureWorldId(Minecraft.getInstance().level);
        if (FabricLoader.getInstance().isModLoaded("waveycapes")) {
            this.metadata.waveyCapeWindPhase = (int) Math.floorMod(System.currentTimeMillis(), 3240L);
        }
        this.metadata.itemAtlasStartTick = com.moulberry.flashback.visuals.ReplayTextureClock.ITEMS.liveTicks();
        this.metadata.blockAtlasStartTick = com.moulberry.flashback.visuals.ReplayTextureClock.BLOCKS.liveTicks();

        String worldName = null;
        ServerData serverData = Minecraft.getInstance().getCurrentServer();
        if (serverData != null) {
            worldName = serverData.name;
            if (worldName.equalsIgnoreCase(I18n.get("selectServer.defaultName"))) {
                worldName = null;
            }
        } else {
            IntegratedServer integratedServer = Minecraft.getInstance().getSingleplayerServer();
            if (integratedServer != null) {
                worldName = integratedServer.worldData.getLevelName();
                if (worldName.equalsIgnoreCase(I18n.get("selectWorld.newWorld"))) {
                    worldName = null;
                }
            }
        }
        this.metadata.worldName = worldName;
    }

    private static boolean shouldCreateUiOverlayRecorder() {
        if (!Flashback.getConfig().recording.recordUiOverlay) {
            Flashback.LOGGER.warn("UI overlay recording is disabled by config (recordUiOverlay=false). Inventory/chat/container UI will not appear in replay preview or exported videos for this recording.");
            return false;
        }

        if (Flashback.shouldBlockUiOverlayCaptureForIris()) {
            Flashback.warnAboutIrisAmdShaderRisk();
            Flashback.LOGGER.warn("UI overlay recording is disabled for this Iris shader session by the advanced safety policy. Set advanced.disableUiOverlayCaptureWithIrisShaders=false to allow GUI-only UI capture.");
            return false;
        }

        return true;
    }

    private static void logUiOverlayRecorderState(boolean created) {
        var config = Flashback.getConfig();
        Flashback.LOGGER.info(
            "UI overlay recording effective state: recordUiOverlay={}, captureFps={}, disableUiOverlayCaptureWithIrisShaders={}, irisLoaded={}, irisShadersActive={}, recorderCreated={}",
            config.recording.recordUiOverlay,
            config.recording.uiOverlayCaptureFps,
            config.advanced.disableUiOverlayCaptureWithIrisShaders,
            Flashback.isIrisLoaded(),
            IrisShaderCompatibility.isShaderPackInUse(),
            created
        );
    }

    public boolean readyToWrite() {
        return !this.closeForWriting && !this.needsInitialSnapshot && !this.wasPaused;
    }

    public int getWrittenTicks() {
        return this.writtenTicks;
    }

    public @Nullable UiOverlayRecorder getUiOverlayRecorder() {
        return this.uiOverlayRecorder;
    }

    public void putDistantHorizonsPaths(Map<String, File> paths) {
        this.metadata.distantHorizonPaths.putAll(paths);
    }

    public void addMarker(ReplayMarker marker) {
        this.metadata.replayMarkers.put(this.writtenTicks, marker);
    }

    public void submitCustomTask(Consumer<ReplayWriter> consumer) {
        if (!this.readyToWrite()) {
            return;
        }

        this.asyncReplaySaver.submit(consumer);
    }

    public void setRegistryAccess(RegistryAccess registryAccess) {
        this.asyncReplaySaver.submit(writer -> writer.setRegistryAccess(registryAccess));
        this.gamePacketCodec = GameProtocols.CLIENTBOUND_TEMPLATE.bind(RegistryFriendlyByteBuf.decorator(registryAccess)).codec();
    }

    public String getDebugString() {
        StringBuilder builder = new StringBuilder();
        builder.append("[Flashback] Recording. T: ");
        builder.append(this.writtenTicks);
        builder.append(". S: ");
        builder.append(this.metadata.chunks.size());
        builder.append(" (");
        builder.append(this.writtenTicksInChunk);
        builder.append("/");
        builder.append(CHUNK_LENGTH_SECONDS*20);
        builder.append(")");
        return builder.toString();
    }

    private PositionAndAngle lastPlayerPositionAndAngle = null;
    private float lastPlayerPositionAndAnglePartialTick;
    private final TreeMap<Float, PositionAndAngle> partialPositions = new TreeMap<>();
    private int trackAccuratePositionCounter = 10;
    private final List<FlashbackCameraState.Sample> cameraStateSamples = new ArrayList<>();
    private final List<FlashbackCameraModState.Sample> cameraModStateSamples = new ArrayList<>();
    private final List<RecordedPlayerAnimation.Sample> playerAnimationSamples = new ArrayList<>();
    private final double[] lastPlayerAnimationTimes = new double[RecordedPlayerAnimation.Track.values().length];
    private final Map<RecordedEntityAnimation.Key, Double> lastEntityAnimationTimes = new HashMap<>();
    private final List<RecordedEntityAnimation.Sample> entityAnimationSamples = new ArrayList<>();
    private double lastCameraStateSampleTick = -1.0;

    public void trackPartialPosition(Entity entity, float partialTick) {
        int localPlayerUpdatesPerSecond = Flashback.getConfig().recording.localPlayerUpdatesPerSecond;
        if (localPlayerUpdatesPerSecond <= 20) {
            return;
        }

        double x = Mth.lerp(partialTick, entity.xo, entity.getX());
        double y = Mth.lerp(partialTick, entity.yo, entity.getY());
        double z = Mth.lerp(partialTick, entity.zo, entity.getZ());
        float yaw = entity.getViewYRot(partialTick);
        float pitch = entity.getViewXRot(partialTick);
        this.partialPositions.put(partialTick, new PositionAndAngle(x, y, z, yaw, pitch));
    }

    public void startTick() {
        writeRtc(this.forceRtcSync);
        this.forceRtcSync = false;
    }

    private void writeRtc(boolean force) {
        if (this.needsInitialSnapshot || this.closeForWriting) {
            return;
        }

        Instant now = Instant.now();
        long epochMilli = now.toEpochMilli();

        long predicted = this.lastRtcEpochMilli + 50;
        this.lastRtcEpochMilli = epochMilli;

        long delta = epochMilli - predicted;
        if (!force && delta == 0) {
            return;
        }

        byte byteDelta = (byte) delta;

        if (force || byteDelta != delta) {
            this.asyncReplaySaver.submit(writer -> {
                writer.startAction(ActionRealTimeClock.INSTANCE);
                writer.friendlyByteBuf().writeByte(0);
                writer.friendlyByteBuf().writeLong(epochMilli);
                writer.finishAction(ActionRealTimeClock.INSTANCE);
            });
        } else {
            if (byteDelta == 0) throw new IllegalStateException();
            this.asyncReplaySaver.submit(writer -> {
                writer.startAction(ActionRealTimeClock.INSTANCE);
                writer.friendlyByteBuf().writeByte(byteDelta);
                writer.finishAction(ActionRealTimeClock.INSTANCE);
            });
        }
    }

    private FlashbackCameraState.@Nullable RenderedView lastRenderedCamera;
    private final CinematicMusicState cinematicMusic = new CinematicMusicState();

    public void trackCameraState(Camera camera, CameraRenderState rendered, boolean bobView, float partialTick, float hudPartialTick,
                                 CameraPresentation.@Nullable FirstPerson firstPerson) {
        this.trackCameraState(camera, rendered, bobView, partialTick, hudPartialTick, false, firstPerson);
    }

    private void trackCameraState(Camera camera, @Nullable CameraRenderState rendered, boolean bobView, float partialTick,
                                  float hudPartialTick, boolean pausingUiTick, CameraPresentation.@Nullable FirstPerson firstPerson) {
        if (this.closeForWriting || this.isPaused || (!pausingUiTick && Minecraft.getInstance().isPaused())) {
            return;
        }

        double sampleTick = this.writtenTicks + 1.0 + partialTick;
        if (this.lastCameraStateSampleTick >= 0.0 && sampleTick - this.lastCameraStateSampleTick < 20.0 / 60.0) {
            return;
        }

        Entity cameraEntity = camera.entity();
        Vec3 position = rendered == null ? camera.position() : rendered.pos;
        boolean detached = camera.isDetached();
        if (rendered != null) {
            var cinematic = CinematicCameraState.capture();
            var unbound = CameraUnboundReplay.capture();
            var presentation = new CameraPresentation(ShoulderCrosshairState.capture(), ZoomCameraState.capture(hudPartialTick),
                CinematicFocusState.capture(), this.cinematicMusic.capture(sampleTick, partialTick), cinematic.passiveChat(),
                detached ? ShoulderCameraOpacity.capture(cameraEntity, partialTick) : 1f, firstPerson,
                unbound == null ? null : unbound.state(), cameraEntity == null ? null : cameraEntity.level().dimension().identifier());
            var entityState = rendered.entityRenderState;
            this.lastRenderedCamera = new FlashbackCameraState.RenderedView(rendered.yRot, rendered.xRot, rendered.hudFov,
                entityState.bob, entityState.backwardsInterpolatedWalkDistance, rendered.isFirstPerson && !detached,
                bobView, cinematic.hideHud(), cinematic.hideHand() || unbound != null && unbound.hideHands(),
                cinematic.letterbox(), cinematic.take(), presentation);
        }
        this.cameraStateSamples.add(CameraStateHandler.createSample(
            Mth.clamp(partialTick, 0.0f, 1.0f),
            sampleTick,
            Minecraft.getInstance().options.getCameraType(),
            detached,
            cameraEntity,
            position.x,
            position.y,
            position.z,
            rendered == null ? camera.rotation() : rendered.orientation,
            camera.getFov(),
            this.lastRenderedCamera
        ));
        this.trackCameraModState(sampleTick, cameraEntity);
        this.lastCameraStateSampleTick = sampleTick;
    }

    public void endTickWithContext(boolean close) {
        this.runWithClientPacketContext(() -> this.endTick(close));
    }

    private void endTick(boolean close) {
        if (this.closeForWriting) {
            return;
        } else if (close) {
            this.closeForWriting = true;
        }

        if (this.isPaused) {
            this.wasPaused = true;
        }

        if (this.needsInitialSnapshot) {
            this.needsInitialSnapshot = false;
            this.writeSnapshot(true);
        }

        this.finishedConfiguration |= this.flushPackets();

        Minecraft minecraft = Minecraft.getInstance();

        boolean isLevelLoaded = !(Minecraft.getInstance().gui.screen() instanceof LevelLoadingScreen);
        boolean changedDimensions = false;

        int localPlayerUpdatesPerSecond = Flashback.getConfig().recording.localPlayerUpdatesPerSecond;
        boolean trackAccurateFirstPersonPosition = localPlayerUpdatesPerSecond > 20;
        boolean wroteNewTick = false;

        if (minecraft.level != null && (minecraft.gui.overlay() == null || !minecraft.gui.overlay().isPausing()) &&
                !minecraft.isPaused() && !this.isPaused && isLevelLoaded) {
            this.writeEntityPositions();
            this.writeLocalData();
            RecordedPlayerAnimation.captureItemUse(minecraft.player, 0.0f);

            if (trackAccurateFirstPersonPosition) {
                this.writeAccurateFirstPersonPosition(localPlayerUpdatesPerSecond);
            }
            this.writeCameraState();
            this.writeCameraModState();
            this.writePlayerAnimations();
            this.writeEntityAnimations();
            this.writeSoundscape(minecraft.level);
            var physicsItems = com.moulberry.flashback.compat.ReplayPhysics.captureItems(minecraft.level, false);
            if (physicsItems != null) {
                this.asyncReplaySaver.writeGamePackets(this.gamePacketCodec, List.of(new ClientboundCustomPayloadPacket(physicsItems)));
            }
            var particleBatch = this.particleCapture.drain(minecraft.level);
            if (particleBatch != null) {
                this.asyncReplaySaver.writeGamePackets(this.gamePacketCodec, List.of(new ClientboundCustomPayloadPacket(particleBatch)));
            }
            var environment = ReplayEnvironment.capture();
            if (environment != null && !ReplayEnvironment.same(environment, this.lastEnvironment)) {
                this.asyncReplaySaver.writeGamePackets(this.gamePacketCodec, List.of(new ClientboundCustomPayloadPacket(environment)));
                this.lastEnvironment = environment;
            }

            wroteNewTick = true;
            this.asyncReplaySaver.submit(writer -> writer.startAndFinishAction(ActionNextTick.INSTANCE));
            this.writtenTicksInChunk += 1;
            this.writtenTicks += 1;

            if (this.finishedScreenshot != null) {
                this.asyncReplaySaver.writeIcon(this.finishedScreenshot);
                this.finishedScreenshot = null;
            }
            if (!this.hasTakenScreenshot && ((this.writtenTicks >= 20 && minecraft.gui.screen() == null) || close)) {
                Screenshot.takeScreenshot(minecraft.gameRenderer.mainRenderTarget(), image -> this.finishedScreenshot = image);
                this.hasTakenScreenshot = true;
            }

            // Write chunk after changing dimensions
            ResourceKey<Level> dimension = minecraft.level.dimension();
            if (this.lastDimensionType == null) {
                this.lastDimensionType = dimension;
            } else if (this.lastDimensionType != dimension) {
                this.lastDimensionType = dimension;
                changedDimensions = true;
            }
        } else if (trackAccurateFirstPersonPosition) {
            this.updateLastPlayerPositionAndAngle(Minecraft.getInstance().player);
            this.partialPositions.clear();
        }

        if (!wroteNewTick && this.uiOverlayRecorder != null && minecraft.level != null && !this.isPaused &&
            isLevelLoaded && isPausingUiVisible(minecraft)) {
            // UI capture advances the replay clock even while the world is paused.
            // Preserve the stationary camera on the same clock, or playback has a
            // gap for the duration of the open pause screen.
            this.trackCameraState(minecraft.gameRenderer.mainCamera(), null, false, 0.0f, 0.0f, true, null);
            this.writeCameraState();
            this.writeCameraModState();
            this.writePlayerAnimations();
            this.writeEntityAnimations();
            this.writeSoundscape(minecraft.level);
            wroteNewTick = true;
            this.asyncReplaySaver.submit(writer -> writer.startAndFinishAction(ActionNextTick.INSTANCE));
            this.writtenTicksInChunk += 1;
            this.writtenTicks += 1;
        }

        this.finishedPausing |= this.wasPaused && !this.isPaused;

        boolean writeChunk = close;
        if (minecraft.level != null) {
            boolean finished = this.finishedConfiguration || this.finishedPausing;
            writeChunk |= this.writtenTicksInChunk >= CHUNK_LENGTH_SECONDS*20 || this.animationBytesInChunk >= CHUNK_ANIMATION_BYTES
                || finished || changedDimensions;
        }

        if (writeChunk) {
            // Add an extra tick to avoid edge-cases with 0-length replay chunks
            if (this.writtenTicksInChunk == 0 || !wroteNewTick) {
                this.asyncReplaySaver.submit(writer -> writer.startAndFinishAction(ActionNextTick.INSTANCE));
                this.writtenTicksInChunk += 1;
                this.writtenTicks += 1;
            }

            int chunkId = this.metadata.chunks.size();
            String chunkName = "c" + chunkId + ".flashback";

            if (changedDimensions && Flashback.getConfig().recording.markDimensionChanges) {
                this.addMarker(new ReplayMarker(0xAA00AA, null, "Changed Dimension"));
            }

            var chunkMeta = new FlashbackChunkMeta();
            chunkMeta.duration = this.writtenTicksInChunk;
            this.metadata.chunks.put(chunkName, chunkMeta);
            this.metadata.totalTicks = this.writtenTicks;
            this.metadata.recordedParticleTypes = this.particleCapture.recordedTypes();
            this.metadata.recordedSoundOrigins = this.soundscape.origins();
            this.soundscape.beginChunk();
            String metadata = GSON.toJson(this.metadata.toJson());

            this.asyncReplaySaver.writeReplayChunk(chunkName, metadata);

            this.writtenTicksInChunk = 0;
            this.animationBytesInChunk = 0;

            if (!close) {
                // When we finish pausing, we write the snapshot as normal packets directly
                if (this.finishedPausing) {
                    this.asyncReplaySaver.submit(ReplayWriter::startSnapshot);
                    this.asyncReplaySaver.submit(ReplayWriter::endSnapshot);
                    this.writeSnapshot(false);
                } else {
                    this.writeSnapshot(true);
                }
            }

            this.finishedPausing = false;
            this.finishedConfiguration = false;
            if (minecraft.level != null) {
                this.lastDimensionType = minecraft.level.dimension();
            }
        }

        if (!this.isPaused) {
            this.wasPaused = false;
        }
    }

    private static boolean isPausingUiVisible(Minecraft minecraft) {
        return minecraft.isPaused() || (minecraft.gui.overlay() != null && minecraft.gui.overlay().isPausing());
    }

    private void writeCameraState() {
        if (this.cameraStateSamples.isEmpty()) {
            return;
        }

        FlashbackCameraState cameraState = new FlashbackCameraState(List.copyOf(this.cameraStateSamples));
        this.asyncReplaySaver.submit(writer -> {
            writer.startAction(ActionCameraState.INSTANCE);
            FlashbackCameraState.STREAM_CODEC.encode(writer.friendlyByteBuf(), cameraState);
            writer.finishAction(ActionCameraState.INSTANCE);
        });
        this.cameraStateSamples.clear();
    }

    private void trackCameraModState(double sampleTick, @Nullable Entity cameraEntity) {
        if (!CameraModCompatibility.isDoABarrelRollLoaded()) {
            return;
        }

        Set<UUID> sampledEntities = new HashSet<>();
        this.trackDoABarrelRollState(sampleTick, cameraEntity, sampledEntities);
        this.trackDoABarrelRollState(sampleTick, Minecraft.getInstance().player, sampledEntities);
    }

    private void trackDoABarrelRollState(double sampleTick, @Nullable Entity entity, Set<UUID> sampledEntities) {
        if (entity == null || !sampledEntities.add(entity.getUUID())) {
            return;
        }

        CameraModCompatibility.DoABarrelRollState doABarrelRollState = CameraModCompatibility.readDoABarrelRollState(entity);
        if (doABarrelRollState == null) {
            return;
        }

        this.cameraModStateSamples.add(new FlashbackCameraModState.Sample(
            sampleTick,
            entity.getUUID(),
            CameraModCompatibility.FLAG_DO_A_BARREL_ROLL,
            doABarrelRollState.rolling(),
            doABarrelRollState.roll(),
            doABarrelRollState.prevRoll()
        ));
    }

    private void writeCameraModState() {
        if (this.cameraModStateSamples.isEmpty()) {
            return;
        }

        FlashbackCameraModState cameraModState = new FlashbackCameraModState(List.copyOf(this.cameraModStateSamples));
        this.asyncReplaySaver.submit(writer -> {
            writer.startAction(ActionCameraModState.INSTANCE);
            FlashbackCameraModState.STREAM_CODEC.encode(writer.friendlyByteBuf(), cameraModState);
            writer.finishAction(ActionCameraModState.INSTANCE);
        });
        this.cameraModStateSamples.clear();
    }

    public double reservePlayerAnimationSample(RecordedPlayerAnimation.Track track, float partialTick) {
        if (this.closeForWriting || this.isPaused || Minecraft.getInstance().isPaused()) return Double.NaN;
        double time = this.writtenTicks + 1.0 + Mth.clamp(partialTick, 0.0f, 1.0f);
        int index = track.ordinal();
        if (!Double.isFinite(time) || time - this.lastPlayerAnimationTimes[index] < 20.0 / 60.0 - 0.00001) {
            return Double.NaN;
        }
        this.lastPlayerAnimationTimes[index] = time;
        return time;
    }

    public void addPlayerAnimationSample(RecordedPlayerAnimation.Sample sample) {
        this.playerAnimationSamples.add(sample);
    }

    public double reserveEntityAnimationSample(RecordedEntityAnimation.Key key, float partialTick, boolean event) {
        return this.reserveEntityAnimationSample(key, partialTick, event ? 0 : 20.0 / 60.0 - 0.00001);
    }

    public double reserveEntityAnimationSample(RecordedEntityAnimation.Key key, float partialTick, double interval) {
        if (this.closeForWriting || this.isPaused || Minecraft.getInstance().isPaused()) return Double.NaN;
        double time = this.writtenTicks + 1.0 + Mth.clamp(partialTick, 0.0f, 1.0f);
        if (!Double.isFinite(time)) return Double.NaN;
        double previous = this.lastEntityAnimationTimes.getOrDefault(key, Double.NEGATIVE_INFINITY);
        if (interval > 0 && time - previous < interval) return Double.NaN;
        this.lastEntityAnimationTimes.put(key, time);
        return time;
    }

    public void addEntityAnimationSample(RecordedEntityAnimation.Sample sample) {
        this.entityAnimationSamples.add(sample);
    }

    private void writeEntityAnimations() {
        if (this.entityAnimationSamples.isEmpty()) return;
        var samples = List.copyOf(this.entityAnimationSamples);
        this.entityAnimationSamples.clear();
        for (var sample : samples) this.animationBytesInChunk += sample.values().length * Float.BYTES + 48;
        if (this.lastEntityAnimationTimes.size() > 4096) {
            this.lastEntityAnimationTimes.values().removeIf(time -> time < this.writtenTicks - 40);
        }
        this.asyncReplaySaver.submit(writer -> {
            writer.startAction(ActionEntityAnimation.INSTANCE);
            for (var sample : samples) sample.write(writer.friendlyByteBuf());
            writer.finishAction(ActionEntityAnimation.INSTANCE);
        });
    }

    private void writePlayerAnimations() {
        if (this.playerAnimationSamples.isEmpty()) return;
        var samples = List.copyOf(this.playerAnimationSamples);
        this.playerAnimationSamples.clear();
        this.asyncReplaySaver.submit(writer -> {
            writer.startAction(ActionPlayerAnimation.INSTANCE);
            for (var sample : samples) sample.write(writer.friendlyByteBuf());
            writer.finishAction(ActionPlayerAnimation.INSTANCE);
        });
    }

    private void writeAccurateFirstPersonPosition(int localPlayerUpdatesPerSecond) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            this.lastPlayerPositionAndAngle = null;
            this.partialPositions.clear();
            return;
        }

        if (this.lastPlayerPositionAndAngle != null) {
            int divisions = localPlayerUpdatesPerSecond / 20;
            Minecraft.getInstance().mouseHandler.handleAccumulatedMovement();
            float nextPartialTick = Minecraft.getInstance().deltaTracker.getGameTimeDeltaPartialTick(true);

            double nextX = Mth.lerp(nextPartialTick, player.xo, player.getX());
            double nextY = Mth.lerp(nextPartialTick, player.yo, player.getY());
            double nextZ = Mth.lerp(nextPartialTick, player.zo, player.getZ());
            float nextYaw = player.getViewYRot(nextPartialTick);
            float nextPitch = player.getViewXRot(nextPartialTick);
            PositionAndAngle nextPosition = new PositionAndAngle(nextX, nextY, nextZ, nextYaw, nextPitch);

            if (!this.lastPlayerPositionAndAngle.equals(nextPosition)) {
                this.trackAccuratePositionCounter = 10;
            } else if (this.trackAccuratePositionCounter > 0) {
                this.trackAccuratePositionCounter -= 1;
            }

            if (this.trackAccuratePositionCounter > 0) {
                List<PositionAndAngle> interpolatedPositions = new ArrayList<>();

                for (int i = 0; i <= divisions; i++) {
                    float amount = (float) i / divisions;

                    float floorPartial = -1.0f + this.lastPlayerPositionAndAnglePartialTick;
                    PositionAndAngle floorPosition = this.lastPlayerPositionAndAngle;
                    float ceilPartial = 1.0f + nextPartialTick;
                    PositionAndAngle ceilPosition = nextPosition;

                    Map.Entry<Float, PositionAndAngle> floorEntry = this.partialPositions.floorEntry(amount);
                    Map.Entry<Float, PositionAndAngle> ceilEntry = this.partialPositions.ceilingEntry(Math.nextUp(amount));

                    if (floorEntry != null) {
                        floorPartial = floorEntry.getKey();
                        floorPosition = floorEntry.getValue();
                    }
                    if (ceilEntry != null) {
                        ceilPartial = ceilEntry.getKey();
                        ceilPosition = ceilEntry.getValue();
                    }

                    double lerpAmount = 0.5;
                    if (!Objects.equals(floorPartial, ceilPartial)) {
                        lerpAmount = (amount - floorPartial) / (ceilPartial - floorPartial);
                    }

                    PositionAndAngle interpolatedPosition = floorPosition.lerp(ceilPosition, lerpAmount);
                    interpolatedPositions.add(interpolatedPosition);
                }

                FlashbackAccurateEntityPosition accurateEntityPosition = new FlashbackAccurateEntityPosition(player.getId(), interpolatedPositions);
                this.asyncReplaySaver.submit(writer -> {
                    writer.startAction(ActionAccuratePlayerPosition.INSTANCE);
                    FlashbackAccurateEntityPosition.STREAM_CODEC.encode(writer.friendlyByteBuf(), accurateEntityPosition);
                    writer.finishAction(ActionAccuratePlayerPosition.INSTANCE);
                });
            }
        }

        this.updateLastPlayerPositionAndAngle(player);
        this.partialPositions.clear();
    }

    private void updateLastPlayerPositionAndAngle(@Nullable LocalPlayer player) {
        Map.Entry<Float, PositionAndAngle> floorEntry = this.partialPositions.floorEntry(1.0f);
        if (floorEntry != null) {
            this.lastPlayerPositionAndAngle = floorEntry.getValue();
            this.lastPlayerPositionAndAnglePartialTick = floorEntry.getKey();
        } else if (player != null) {
            double x = player.xo;
            double y = player.yo;
            double z = player.zo;
            float yaw = player.getViewYRot(0.0f);
            float pitch = player.getViewXRot(0.0f);

            this.lastPlayerPositionAndAngle = new PositionAndAngle(x, y, z, yaw, pitch);
            this.lastPlayerPositionAndAnglePartialTick = 1.0f;
        } else {
            this.lastPlayerPositionAndAngle = null;
        }
    }

    public boolean isPaused() {
        return this.isPaused;
    }

    public void setPaused(boolean paused) {
        this.isPaused = paused;
    }

    public Path finish() {
        Path recordFolder = this.asyncReplaySaver.finish();

        if (this.uiOverlayRecorder != null) {
            UiOverlayCapture.flushRecorder(this.uiOverlayRecorder);
            this.uiOverlayRecorder.finish(this.metadata);
            try {
                java.nio.file.Files.writeString(recordFolder.resolve("metadata.json"), GSON.toJson(this.metadata.toJson()), StandardCharsets.UTF_8);
            } catch (IOException e) {
                Flashback.LOGGER.warn("Failed to write replay metadata with UI overlay information", e);
            }
        }

        return recordFolder;
    }

    private static boolean shouldRecordHotbarData() {
        return Flashback.getConfig().recording.recordHotbar || Flashback.getConfig().recording.recordUiOverlay;
    }

    private void writeLocalData() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }
        // Reset local player data if player object changes
        if (this.lastLocalPlayer == null || this.lastLocalPlayer.get() != player) {
            this.resetLastLocalData();
            this.lastLocalPlayer = new WeakReference<>(player);
        }

        List<Packet<? super ClientGamePacketListener>> gamePackets = new ArrayList<>();

        if (shouldRecordHotbarData()) {
            if (player.experienceProgress != this.lastExperienceProgress || player.totalExperience != this.lastTotalExperience ||
                    player.experienceLevel != this.lastExperienceLevel) {
                this.lastExperienceProgress = player.experienceProgress;
                this.lastTotalExperience = player.totalExperience;
                this.lastExperienceLevel = player.experienceLevel;
                gamePackets.add(new ClientboundSetExperiencePacket(player.experienceProgress, player.totalExperience, player.experienceLevel));
            }

            FoodData foodData = player.getFoodData();
            if (foodData.getFoodLevel() != this.lastFoodLevel || foodData.getSaturationLevel() != this.lastSaturationLevel) {
                this.lastFoodLevel = foodData.getFoodLevel();
                this.lastSaturationLevel = foodData.getSaturationLevel();
                gamePackets.add(new ClientboundSetHealthPacket(player.getHealth(), foodData.getFoodLevel(), foodData.getSaturationLevel()));
            }

            int selectedSlot = player.getInventory().getSelectedSlot();
            if (selectedSlot != this.lastSelectedSlot) {
                gamePackets.add(new ClientboundSetHeldSlotPacket(selectedSlot));
                this.lastSelectedSlot = selectedSlot;
            }
        }

        // Update entity data
        SynchedEntityData.DataItem<?>[] items = Minecraft.getInstance().player.getEntityData().itemsById;
        List<SynchedEntityData.DataValue<?>> changedData = new ArrayList<>();
        for (int i = 0; i < items.length; i++) {
            SynchedEntityData.DataItem<?> dataItem = items[i];
            Object value = dataItem.value().value();

            if (i >= this.lastPlayerEntityMeta.size()) {
                this.lastPlayerEntityMeta.add(i, value);
            } else {
                Object old = this.lastPlayerEntityMeta.get(i);
                if (!Objects.equals(old, value)) {
                    this.lastPlayerEntityMeta.set(i, value);
                    changedData.add(dataItem.value());
                }
            }
        }

        if (!changedData.isEmpty()) {
            gamePackets.add(new ClientboundSetEntityDataPacket(player.getId(), changedData));
        }

        // Update equipment
        List<Pair<EquipmentSlot, ItemStack>> changedSlots = new ArrayList<>();
        for (EquipmentSlot equipmentSlot : EquipmentSlot.values()) {
            ItemStack itemStack = player.getItemBySlot(equipmentSlot);

            if (!this.lastPlayerEquipment.containsKey(equipmentSlot) || !ItemStack.matches(this.lastPlayerEquipment.get(equipmentSlot), itemStack)) {
                ItemStack copied = itemStack.copy();
                this.lastPlayerEquipment.put(equipmentSlot, copied);
                changedSlots.add(Pair.of(equipmentSlot, copied));
            }
        }
        if (!changedSlots.isEmpty()) {
            gamePackets.add(new ClientboundSetEquipmentPacket(player.getId(), changedSlots));
        }

        if (shouldRecordHotbarData()) {
            for (int i = 0; i < this.lastHotbarItems.length; i++) {
                ItemStack hotbarItem = player.getInventory().getItem(i);

                if (this.lastHotbarItems[i] == null || !ItemStack.matches(this.lastHotbarItems[i], hotbarItem)) {
                    ItemStack copied = hotbarItem.copy();
                    this.lastHotbarItems[i] = copied;
                    gamePackets.add(new ClientboundContainerSetSlotPacket(0, 0, i, copied));
                }
            }
        }

        // Update breaking
        MultiPlayerGameMode multiPlayerGameMode = Minecraft.getInstance().gameMode;
        if (multiPlayerGameMode == null) {
            this.lastDestroyPos = null;
            this.lastDestroyProgress = -1;
        } else {
            BlockPos destroyPos = multiPlayerGameMode.destroyBlockPos.immutable();
            int destroyProgress = multiPlayerGameMode.getDestroyStage();

            boolean changed = destroyProgress != this.lastDestroyProgress;
            if (destroyProgress >= 0) {
                changed |= !destroyPos.equals(this.lastDestroyPos);
            }

            if (changed) {
                gamePackets.add(new ClientboundBlockDestructionPacket(player.getId(), destroyPos, destroyProgress));
            }

            this.lastDestroyPos = destroyPos;
            this.lastDestroyProgress = destroyProgress;
        }

        // Update swinging
        var currentSwing = player.getCurrentSwing();
        int swingTime = player.swingState.ticks;
        if (currentSwing != null && (!this.wasSwinging || this.lastSwingTime > swingTime)) {
            gamePackets.add(new ClientboundSwingAnimationPacket(player, currentSwing.hand(), currentSwing.animation()));
        }
        this.lastSwingTime = swingTime;
        this.wasSwinging = currentSwing != null;

        gamePackets.add(new ClientboundSetEntityMotionPacket(player.getId(), player.getDeltaMovement()));

        this.asyncReplaySaver.writeGamePackets(this.gamePacketCodec, gamePackets);
    }

    private void resetLastLocalData() {
        this.lastPlayerEntityMeta.clear();
        this.lastPlayerEquipment.clear();
        this.lastDestroyPos = null;
        this.lastDestroyProgress = -1;
        this.lastSelectedSlot = -1;
        this.lastExperienceProgress = -1;
        this.lastTotalExperience = -1;
        this.lastExperienceLevel = -1;
        this.lastFoodLevel = -1;
        this.lastSaturationLevel = -1;
        Arrays.fill(this.lastHotbarItems, null);
    }

    private void writeEntityPositions() {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            this.lastPositions.clear();
            return;
        }

        record IdWithPosition(int id, Position position) {}
        List<IdWithPosition> changedPositions = new ArrayList<>();

        for (Entity entity : level.entitiesForRendering()) {
            if (PacketHelper.shouldIgnoreEntity(entity)) {
                continue;
            }

            Position position;

            float headRot = entity.getYHeadRot();
            if (entity instanceof LivingEntity livingEntity) {
                headRot = livingEntity.lerpHeadSteps > 0 ? (float) livingEntity.lerpYHeadRot : livingEntity.getYHeadRot();
            }

            var xyz = entity.trackingPosition();
            position = new Position(xyz.x, xyz.y, xyz.z, entity.getYRot(), entity.getXRot(), headRot, entity.onGround());
            Position lastPosition = this.lastPositions.get(entity);

            if (!Objects.equals(position, lastPosition)) {
                this.lastPositions.put(entity, position);
                changedPositions.add(new IdWithPosition(entity.getId(), position));
            }
        }

        if (changedPositions.isEmpty()) {
            return;
        }

        this.asyncReplaySaver.submit(writer -> {
            writer.startAction(ActionMoveEntities.INSTANCE);
            RegistryFriendlyByteBuf friendlyByteBuf = writer.friendlyByteBuf();

            friendlyByteBuf.writeVarInt(1);
            friendlyByteBuf.writeResourceKey(level.dimension());

            friendlyByteBuf.writeVarInt(changedPositions.size());
            for (IdWithPosition changedPosition : changedPositions) {
                friendlyByteBuf.writeVarInt(changedPosition.id);
                friendlyByteBuf.writeDouble(changedPosition.position.x);
                friendlyByteBuf.writeDouble(changedPosition.position.y);
                friendlyByteBuf.writeDouble(changedPosition.position.z);
                friendlyByteBuf.writeFloat(changedPosition.position.yaw);
                friendlyByteBuf.writeFloat(changedPosition.position.pitch);
                friendlyByteBuf.writeFloat(changedPosition.position.headYRot);
                friendlyByteBuf.writeBoolean(changedPosition.position.onGround);
            }

            writer.finishAction(ActionMoveEntities.INSTANCE);
        });
    }

    public boolean flushPackets() {
        if (this.pendingPackets.isEmpty()) {
            return false;
        }

        boolean endedConfiguration = false;

        List<Packet<? super ClientGamePacketListener>> gamePackets = new ArrayList<>();
        List<Packet<? super ClientConfigurationPacketListener>> configurationPackets = new ArrayList<>();

        PacketWithPhase packet;
        while ((packet = this.pendingPackets.poll()) != null) {
            if (packet.phase == ConnectionProtocol.PLAY) {
                if (!configurationPackets.isEmpty()) {
                    this.asyncReplaySaver.writeConfigurationPackets(this.configurationPacketCodec, configurationPackets);
                    configurationPackets.clear();
                }

                gamePackets.add(((Packet<? super ClientGamePacketListener>) packet.packet));

                if (packet.packet instanceof ClientboundLoginPacket) {
                    this.asyncReplaySaver.writeGamePackets(this.gamePacketCodec, gamePackets);
                    gamePackets.clear();

                    this.writeCreateLocalPlayer();
                }

                if (this.isConfiguring) {
                    endedConfiguration = true;
                    this.isConfiguring = false;
                }
            } else if (packet.phase == ConnectionProtocol.CONFIGURATION) {
                if (!gamePackets.isEmpty()) {
                    this.asyncReplaySaver.writeGamePackets(this.gamePacketCodec, gamePackets);
                    gamePackets.clear();
                }

                configurationPackets.add(((Packet<? super ClientConfigurationPacketListener>) packet.packet));

                this.isConfiguring = true;
            } else {
                throw new IllegalArgumentException("Unsupported phase: " + packet.phase);
            }
        }

        if (!configurationPackets.isEmpty()) {
            this.asyncReplaySaver.writeConfigurationPackets(this.configurationPacketCodec, configurationPackets);
        }
        if (!gamePackets.isEmpty()) {
            this.asyncReplaySaver.writeGamePackets(this.gamePacketCodec, gamePackets);

            if (this.isConfiguring) {
                endedConfiguration = true;
                this.isConfiguring = false;
            }
        }

        return endedConfiguration;
    }

    private void writeCreateLocalPlayer() {
        LocalPlayer localPlayer = Minecraft.getInstance().player;
        if (localPlayer != null) {
            UUID uuid = localPlayer.getUUID();
            double x = localPlayer.getX();
            double y = localPlayer.getY();
            double z = localPlayer.getZ();
            float xRot = localPlayer.getXRot();
            float yRot = localPlayer.getYRot();
            float yHeadRot = localPlayer.getYHeadRot();
            Vec3 deltaMovement = localPlayer.getDeltaMovement();

            GameProfile currentProfile = localPlayer.getGameProfile();

            ImmutableMultimap.Builder<String, Property> propertyMapBuilder = ImmutableMultimap.builder();
            propertyMapBuilder.putAll(Minecraft.getInstance().getGameProfile().properties());
            propertyMapBuilder.putAll(currentProfile.properties());
            GameProfile newProfile = new GameProfile(currentProfile.id(), currentProfile.name(), new PropertyMap(propertyMapBuilder.build()));
            int gameModeId = Minecraft.getInstance().gameMode.getPlayerMode().getId();

            this.asyncReplaySaver.submit(writer -> {
                writer.startAction(ActionCreateLocalPlayer.INSTANCE);

                RegistryFriendlyByteBuf registryFriendlyByteBuf = writer.friendlyByteBuf();
                registryFriendlyByteBuf.writeUUID(uuid);
                registryFriendlyByteBuf.writeDouble(x);
                registryFriendlyByteBuf.writeDouble(y);
                registryFriendlyByteBuf.writeDouble(z);
                registryFriendlyByteBuf.writeFloat(xRot);
                registryFriendlyByteBuf.writeFloat(yRot);
                registryFriendlyByteBuf.writeFloat(yHeadRot);
                registryFriendlyByteBuf.writeDouble(deltaMovement.x());
                registryFriendlyByteBuf.writeDouble(deltaMovement.y());
                registryFriendlyByteBuf.writeDouble(deltaMovement.z());
                ByteBufCodecs.GAME_PROFILE.encode(registryFriendlyByteBuf, newProfile);
                registryFriendlyByteBuf.writeVarInt(gameModeId);

                writer.finishAction(ActionCreateLocalPlayer.INSTANCE);
            });
        }
    }

    private void runWithClientPacketContext(Runnable runnable) {
        var context = PacketContext.get();
        if (context == null && Minecraft.getInstance().player instanceof PacketContextProvider provider) {
            PacketContext.runWithContext(provider, runnable);
        } else {
            runnable.run();
        }
    }

    public void captureParticle(ClientLevel level, Identifier id, ParticleOptions options, net.minecraft.client.particle.Particle particle,
                                double x, double y, double z, double vx, double vy, double vz) {
        if (level == null || this.isPaused || !this.readyToWrite()) return;
        this.particleCapture.record(level, id, options, particle, x, y, z, vx, vy, vz);
    }

    public void scaleCapturedParticle(net.minecraft.client.particle.Particle particle, float multiplier) {
        this.particleCapture.scale(particle, multiplier);
    }

    public void setCapturedParticleSpeed(net.minecraft.client.particle.Particle particle, double x, double y, double z) {
        this.particleCapture.speed(particle, x, y, z);
    }

    public void writeLevelEvent(int type, BlockPos blockPos, int data, boolean globalEvent) {
        if (!this.readyToWrite()) {
            return;
        }

        runWithClientPacketContext(() -> this.pendingPackets.add(new PacketWithPhase(new ClientboundLevelEventPacket(type, blockPos, data, globalEvent), ConnectionProtocol.PLAY)));
    }

    public void writeSound(Holder<SoundEvent> holder, SoundSource soundSource, double x, double y, double z, float volume, float pitch, long seed) {
        if (!this.readyToWrite()) {
            return;
        }

        runWithClientPacketContext(() -> this.pendingPackets.add(new PacketWithPhase(new ClientboundSoundPacket(holder, soundSource, x, y, z, volume, pitch, seed), ConnectionProtocol.PLAY)));
    }

    public void captureClientSound(net.minecraft.client.resources.sounds.SoundInstance sound) {
        var level = Minecraft.getInstance().level;
        if (level != null && !this.isPaused && this.readyToWrite()) this.soundscape.play(level, sound);
    }

    public void observeAmbience(Iterable<net.minecraft.client.resources.sounds.SoundInstance> sounds) {
        var level = Minecraft.getInstance().level;
        if (level != null && !this.isPaused && this.readyToWrite()) this.soundscape.observeAmbience(level, sounds);
    }

    private void writeSoundscape(ClientLevel level) {
        var batch = this.soundscape.drain(level);
        if (batch == null) return;
        var action = com.moulberry.flashback.action.ActionSoundscape.INSTANCE;
        this.asyncReplaySaver.submit(writer -> {
            writer.startAction(action);
            com.moulberry.flashback.packet.FlashbackSoundscape.STREAM_CODEC.encode(writer.friendlyByteBuf(), batch);
            writer.finishAction(action);
        });
    }

    public void writeEntitySound(Holder<SoundEvent> holder, SoundSource soundSource, Entity entity, float volume, float pitch, long seed) {
        if (!this.readyToWrite()) {
            return;
        }

        runWithClientPacketContext(() -> this.pendingPackets.add(new PacketWithPhase(new ClientboundSoundEntityPacket(holder, soundSource, entity, volume, pitch, seed), ConnectionProtocol.PLAY)));
    }

    public void writePacketAsync(Packet<?> packet, ConnectionProtocol phase) {
        if (packet instanceof ClientboundCustomPayloadPacket custom
            && IgnoredCustomPayloads.isLiveSessionOnly(custom.payload().type().id())) {
            return;
        }

        if (!this.readyToWrite()) {
            this.skippedPacketDueToWaitingForWrite = true;
            return;
        }

        if (packet instanceof ClientboundBundlePacket bundlePacket) {
            for (Packet<? super ClientGamePacketListener> subPacket : bundlePacket.subPackets()) {
                this.writePacketAsync(subPacket, phase);
            }
            return;
        }

        // Convert player chat packets into system chat packets
        if (packet instanceof ClientboundPlayerChatPacket playerChatPacket) {
            try {
                Component content = playerChatPacket.unsignedContent().orElse(Component.literal(playerChatPacket.body().content()));
                Component decorated = playerChatPacket.chatType().decorate(content);
                packet = new ClientboundSystemChatPacket(decorated, false);
            } catch (Exception e) {
                return;
            }
        }

        // Don't save fabric-screen-handler-api packets
        if (packet instanceof ClientboundCustomPayloadPacket customPayloadPacket) {
            if (customPayloadPacket.type().id().getNamespace().startsWith("fabric-screen-handler-api")) {
                return;
            }
        }

        if (IgnoredPacketSet.isIgnored(packet)) {
            return;
        }

        LocalPlayer localPlayer = Minecraft.getInstance().player;
        if (localPlayer != null) {
            try {
                int localPlayerId = localPlayer.getId();
                if (packet instanceof ClientboundSetEntityDataPacket entityDataPacket && entityDataPacket.id() == localPlayerId) {
                    return;
                }
                if (packet instanceof ClientboundSetEquipmentPacket entityEquipmentPacket && entityEquipmentPacket.getEntity() == localPlayerId) {
                    return;
                }
            } catch (Exception ignored) {} // getId can throw if id hasn't been assigned
        }

        this.pendingPackets.add(new PacketWithPhase(packet, phase));
    }

    public void writeSnapshot(boolean asActualSnapshot) {
        Minecraft minecraft = Minecraft.getInstance();

        if (this.skippedPacketDueToWaitingForWrite) {
            // If we skipped a packet, we should run all updates to ensure that
            // the packet changes have been applied to the game state.
            this.skippedPacketDueToWaitingForWrite = false;
            minecraft.runAllTasks();
        }

        if (asActualSnapshot) {
            this.asyncReplaySaver.submit(ReplayWriter::startSnapshot);
        }

        if (this.lastRtcEpochMilli == 0) {
            this.writeRtc(true);
        } else {
            this.forceRtcSync = true;
        }

        ClientLevel level = minecraft.level;
        LocalPlayer localPlayer = minecraft.player;
        ClientPacketListener connection = minecraft.getConnection();
        MultiPlayerGameMode gameMode = minecraft.gameMode;
        ClientChunkCache clientChunkCache = level.getChunkSource();

        AtomicReferenceArray<LevelChunk> chunksList = clientChunkCache.storage.chunks;

        // Configuration data

        List<Packet<? super ClientConfigurationPacketListener>> configurationPackets = new ArrayList<>();

        // Enabled features
        configurationPackets.add(new ClientboundUpdateEnabledFeaturesPacket(FeatureFlags.REGISTRY.toNames(level.enabledFeatures())));

        // Registry data
        RegistryOps<Tag> dynamicOps = localPlayer.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        RegistrySynchronization.packRegistries(dynamicOps, localPlayer.registryAccess(), Set.of(), (resourceKey, list) -> {
            configurationPackets.add(new ClientboundRegistryDataPacket(resourceKey, list));
        });

        // Tags
        Map<ResourceKey<? extends Registry<?>>, TagNetworkSerialization.NetworkPayload> serializedTags = new HashMap<>();
        localPlayer.registryAccess().registries().forEach(entry -> {
            try {
                var tags = TagNetworkSerialization.serializeToNetwork(entry.value());
                serializedTags.put(entry.key(), tags);
            } catch (Exception ignored) {}
        });

        configurationPackets.add(new ClientboundUpdateTagsPacket(serializedTags));

        // Resource packs
        configurationPackets.add(new ClientboundResourcePackPopPacket(Optional.empty()));
        for (ServerPackManager.ServerPackData pack : minecraft.getDownloadedPackSource().manager.packs) {
            configurationPackets.add(new ClientboundResourcePackPushPacket(pack.id, pack.url.toString(), pack.hash == null ? "" : pack.hash.toString(),
                true, Optional.empty()));
        }

        this.asyncReplaySaver.writeConfigurationPackets(this.configurationPacketCodec, configurationPackets);
        List<Packet<? super ClientGamePacketListener>> gamePackets = new ArrayList<>();

        // Login packet
        long hashedSeed = level.getBiomeManager().biomeZoomSeed;
        CommonPlayerSpawnInfo commonPlayerSpawnInfo = new CommonPlayerSpawnInfo(level.dimensionTypeRegistration(), level.dimension(), hashedSeed,
            gameMode.getPlayerMode(), Optional.ofNullable(gameMode.getPreviousPlayerMode()), level.isDebug(), level.getLevelData().isFlat, Optional.empty(), 0,
                level.getSeaLevel());
        var loginPacket = new ClientboundLoginPacket(localPlayer.getId(), level.getLevelData().isHardcore(), connection.levels(),
            1, minecraft.options.getEffectiveRenderDistance(), level.getServerSimulationDistance(),
            localPlayer.isReducedDebugInfo(), localPlayer.shouldShowDeathScreen(), localPlayer.getDoLimitedCrafting(), commonPlayerSpawnInfo, false, false);
        gamePackets.add(loginPacket);

        // Write local player
        this.asyncReplaySaver.writeGamePackets(this.gamePacketCodec, gamePackets);
        gamePackets.clear();
        this.writeCreateLocalPlayer();

        // Create player info update packet
        var infoUpdatePacket = ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(List.of());
        infoUpdatePacket.entries = new ArrayList<>();
        Set<UUID> addedEntries = new HashSet<>();
        Set<UUID> addedWithValidProperties = new HashSet<>();
        for (PlayerInfo info : connection.getListedOnlinePlayers()) {
            boolean isValidProperties = !info.getProfile().properties().isEmpty();
            if (addedEntries.add(info.getProfile().id())) {
                infoUpdatePacket.entries.add(new ClientboundPlayerInfoUpdatePacket.Entry(info.getProfile().id(),
                    info.getProfile(), true, info.getLatency(), info.getGameMode(), info.getTabListDisplayName(), info.showHat(), info.getTabListOrder(), null));
                if (isValidProperties) {
                    addedWithValidProperties.add(info.getProfile().id());
                }
            }
        }
        for (PlayerInfo info : connection.getOnlinePlayers()) {
            boolean isValidProperties = !info.getProfile().properties().isEmpty();
            boolean add = false;
            if (addedEntries.add(info.getProfile().id())) {
                add = true;
            } else if (isValidProperties && !addedWithValidProperties.contains(info.getProfile().id())) {
                infoUpdatePacket.entries.removeIf(entry -> entry.profileId().equals(info.getProfile().id()));
                add = true;
            }
            if (add) {
                infoUpdatePacket.entries.add(new ClientboundPlayerInfoUpdatePacket.Entry(info.getProfile().id(),
                    info.getProfile(), false, info.getLatency(), info.getGameMode(), info.getTabListDisplayName(), info.showHat(), info.getTabListOrder(), null));
                if (isValidProperties) {
                    addedWithValidProperties.add(info.getProfile().id());
                }
            }
        }
        for (AbstractClientPlayer player : level.players()) {
            PlayerInfo info = player.getPlayerInfo();
            if (info != null) {
                boolean isValidProperties = !info.getProfile().properties().isEmpty();
                boolean add = false;
                if (addedEntries.add(info.getProfile().id())) {
                    add = true;
                } else if (isValidProperties && !addedWithValidProperties.contains(info.getProfile().id())) {
                    infoUpdatePacket.entries.removeIf(entry -> entry.profileId().equals(info.getProfile().id()));
                    add = true;
                }
                if (add) {
                    infoUpdatePacket.entries.add(new ClientboundPlayerInfoUpdatePacket.Entry(player.getUUID(),
                        player.getGameProfile(), false, info.getLatency(), info.getGameMode(), info.getTabListDisplayName(), info.showHat(), info.getTabListOrder(), null));
                    if (isValidProperties) {
                        addedWithValidProperties.add(info.getProfile().id());
                    }
                }
            } else if (addedEntries.add(player.getUUID())) {
                infoUpdatePacket.entries.add(new ClientboundPlayerInfoUpdatePacket.Entry(player.getUUID(),
                    player.getGameProfile(), false, 0, GameType.DEFAULT_MODE, player.getDisplayName(), true, 0, null));
            }
        }
        gamePackets.add(infoUpdatePacket);

        // Tab list
        PlayerTabOverlay playerTabOverlay = minecraft.gui.hud.getTabList();
        gamePackets.add(new ClientboundTabListPacket(
            playerTabOverlay.header != null ? playerTabOverlay.header : Component.empty(),
            playerTabOverlay.footer != null ? playerTabOverlay.footer : Component.empty()
        ));

        // Boss bar
        BossHealthOverlay bossOverlay = minecraft.gui.hud.getBossOverlay();
        for (LerpingBossEvent event : bossOverlay.events.values()) {
            gamePackets.add(ClientboundBossEventPacket.createAddPacket(event));
        }

        // Scoreboard
        Scoreboard scoreboard = localPlayer.connection.scoreboard();
        for (PlayerTeam playerTeam : scoreboard.getPlayerTeams()) {
            gamePackets.add(ClientboundSetPlayerTeamPacket.createAddOrModifyPacket(playerTeam, true));
        }
        HashSet<Objective> handledObjectives = new HashSet<>();
        for (DisplaySlot displaySlot : DisplaySlot.values()) {
            Objective objective = scoreboard.getDisplayObjective(displaySlot);
            if (objective != null && handledObjectives.add(objective)) {
                gamePackets.add(new ClientboundSetObjectivePacket(objective, 0));

                for (DisplaySlot displaySlot2 : DisplaySlot.values()) {
                    if (scoreboard.getDisplayObjective(displaySlot2) == objective) {
                        gamePackets.add(new ClientboundSetDisplayObjectivePacket(displaySlot2, objective));
                    }
                }

                for (PlayerScoreEntry playerScoreEntry : scoreboard.listPlayerScores(objective)) {
                    gamePackets.add(new ClientboundSetScorePacket(playerScoreEntry.owner(), objective.getName(), playerScoreEntry.value(),
                            Optional.ofNullable(playerScoreEntry.display()), Optional.ofNullable(playerScoreEntry.numberFormatOverride())));
                }
            }
        }

        // Level info
        WorldBorder worldBorder = level.getWorldBorder();
        gamePackets.add(new ClientboundInitializeBorderPacket(worldBorder));
        gamePackets.add(new ClientboundSetTimePacket(level.getGameTime(), ((ClientClockManagerExt)level.clockManager()).flashback$encodeClockUpdates()));
        gamePackets.add(new ClientboundSetDefaultSpawnPositionPacket(level.getRespawnData()));
        if (level.isRaining()) {
            gamePackets.add(new ClientboundGameEventPacket(ClientboundGameEventPacket.START_RAINING, 0.0f));
        } else {
            gamePackets.add(new ClientboundGameEventPacket(ClientboundGameEventPacket.STOP_RAINING, 0.0f));
        }
        gamePackets.add(new ClientboundGameEventPacket(ClientboundGameEventPacket.RAIN_LEVEL_CHANGE, level.getRainLevel(1.0f)));
        gamePackets.add(new ClientboundGameEventPacket(ClientboundGameEventPacket.THUNDER_LEVEL_CHANGE, level.getThunderLevel(1.0f)));

        // Force light updates
        try {
            while (true) {
                Runnable runnable = level.lightUpdateQueue.poll();
                if (runnable == null) {
                    break;
                } else {
                    runnable.run();
                }
            }
        } catch (Exception e) {
            Flashback.LOGGER.error("Error while running light tasks", e);
        }
        for (int i = 0; i < 256; i++) {
            try {
                if (level.getLightEngine().runLightUpdates() == 0) {
                    break;
                }
            } catch (Exception e) {
                Flashback.LOGGER.error("Error while running light updates", e);
                break;
            }
        }

        writeChunkDataSnapshot(chunksList, clientChunkCache, level, localPlayer, gamePackets);

        if (shouldRecordHotbarData()) {
            this.lastExperienceProgress = localPlayer.experienceProgress;
            this.lastTotalExperience = localPlayer.totalExperience;
            this.lastExperienceLevel = localPlayer.experienceLevel;
            gamePackets.add(new ClientboundSetExperiencePacket(localPlayer.experienceProgress, localPlayer.totalExperience, localPlayer.experienceLevel));

            FoodData foodData = localPlayer.getFoodData();
            this.lastFoodLevel = foodData.getFoodLevel();
            this.lastSaturationLevel = foodData.getSaturationLevel();
            gamePackets.add(new ClientboundSetHealthPacket(localPlayer.getHealth(), foodData.getFoodLevel(), foodData.getSaturationLevel()));

            int selectedSlot = localPlayer.getInventory().getSelectedSlot();
            this.lastSelectedSlot = selectedSlot;
            gamePackets.add(new ClientboundSetHeldSlotPacket(selectedSlot));

            for (int i = 0; i < 9; i++) {
                ItemStack hotbarItem = localPlayer.getInventory().getItem(i);
                this.lastHotbarItems[i] = hotbarItem.copy();
                gamePackets.add(new ClientboundContainerSetSlotPacket(0, 0, i, hotbarItem.copy()));
            }
        }

        // Entity data
        for (Entity entity : level.entitiesForRendering()) {
            if (PacketHelper.shouldIgnoreEntity(entity)) {
                continue;
            }

            if (!(entity instanceof LocalPlayer)) {
                gamePackets.add(PacketHelper.createAddEntity(entity));
            }

            List<SynchedEntityData.DataValue<?>> nonDefaultEntityData = entity.getEntityData().getNonDefaultValues();
            if (nonDefaultEntityData != null && !nonDefaultEntityData.isEmpty()) {
                gamePackets.add(new ClientboundSetEntityDataPacket(entity.getId(), nonDefaultEntityData));
            }

            if (entity instanceof LivingEntity livingEntity) {
                Collection<AttributeInstance> syncableAttributes = livingEntity.getAttributes().getSyncableAttributes();
                if (!syncableAttributes.isEmpty()) {
                    gamePackets.add(new ClientboundUpdateAttributesPacket(entity.getId(), syncableAttributes));
                }

                List<Pair<EquipmentSlot, ItemStack>> changedSlots = new ArrayList<>();
                for (EquipmentSlot equipmentSlot : EquipmentSlot.values()) {
                    ItemStack itemStack = livingEntity.getItemBySlot(equipmentSlot);
                    if (!itemStack.isEmpty()) {
                        changedSlots.add(Pair.of(equipmentSlot, itemStack.copy()));
                    }
                }
                if (!changedSlots.isEmpty()) {
                    gamePackets.add(new ClientboundSetEquipmentPacket(entity.getId(), changedSlots));
                }
            }

            if (entity.isVehicle()) {
                gamePackets.add(new ClientboundSetPassengersPacket(entity));
            }
            if (entity.isPassenger()) {
                gamePackets.add(new ClientboundSetPassengersPacket(entity.getVehicle()));
            }

            if (entity instanceof Leashable leashable && leashable.isLeashed()) {
                gamePackets.add(new ClientboundSetEntityLinkPacket(entity, leashable.getLeashHolder()));
            }
        }

        // Map data
        for (Map.Entry<MapId, MapItemSavedData> entry : level.mapData.entrySet()) {
            MapItemSavedData data = entry.getValue();

            int offsetX = 0;
            int offsetY = 0;
            int sizeX = 128;
            int sizeY = 128;

            if (data.colors.length != sizeX * sizeY) {
                Flashback.LOGGER.error("Unable to save snapshot of map data, expected colour array to be size {}, got {} instead", sizeX * sizeY, data.colors.length);
                continue;
            }

            byte[] colorsCopy = new byte[sizeX * sizeY];
            System.arraycopy(data.colors, 0, colorsCopy, 0, sizeX * sizeY);
            MapItemSavedData.MapPatch patch = new MapItemSavedData.MapPatch(offsetX, offsetY, sizeX, sizeY, colorsCopy);

            ArrayList<MapDecoration> decorations = new ArrayList<>();
            for (MapDecoration decoration : data.getDecorations()) {
                decorations.add(decoration);
            }

            var packet = new ClientboundMapItemDataPacket(entry.getKey(), data.scale, data.locked, decorations, patch);
            gamePackets.add(packet);
        }

        writeCustomSnapshot(gamePackets::add);
        var physicsItems = com.moulberry.flashback.compat.ReplayPhysics.captureItems(level, true);
        if (physicsItems != null) {
            gamePackets.add(new ClientboundCustomPayloadPacket(physicsItems));
        }

        this.asyncReplaySaver.writeGamePackets(this.gamePacketCodec, gamePackets);
        this.writeChestLidSnapshot(chunksList);

        if (asActualSnapshot) {
            this.asyncReplaySaver.submit(ReplayWriter::endSnapshot);
        }
    }

    private void writeChestLidSnapshot(AtomicReferenceArray<LevelChunk> chunks) {
        record Lid(BlockPos pos, float openness, boolean opening) {}
        List<Lid> lids = new ArrayList<>();
        for (int i = 0; i < chunks.length(); i++) {
            var chunk = chunks.get(i);
            if (chunk == null) continue;
            for (var blockEntity : chunk.getBlockEntities().values()) {
                ChestLidController controller = switch (blockEntity) {
                    case ChestBlockEntity chest -> chest.chestLidController;
                    case EnderChestBlockEntity chest -> chest.chestLidController;
                    default -> null;
                };
                if (controller == null || !ReplayServer.tracksChestLid(blockEntity.getBlockState().getBlock())) continue;

                float openness = controller.getOpenness(1f);
                if (openness > 0f || controller.shouldBeOpen) {
                    lids.add(new Lid(blockEntity.getBlockPos(), openness, controller.shouldBeOpen));
                }
            }
        }

        this.asyncReplaySaver.submit(writer -> {
            writer.startAction(ActionChestLidSnapshot.INSTANCE);
            var buffer = writer.friendlyByteBuf();
            buffer.writeVarInt(lids.size());
            for (Lid lid : lids) {
                buffer.writeBlockPos(lid.pos());
                buffer.writeFloat(lid.openness());
                buffer.writeBoolean(lid.opening());
            }
            writer.finishAction(ActionChestLidSnapshot.INSTANCE);
        });
    }

    private void writeChunkDataSnapshot(AtomicReferenceArray<LevelChunk> chunksList, ClientChunkCache clientChunkCache, ClientLevel level, LocalPlayer localPlayer, List<Packet<? super ClientGamePacketListener>> gamePackets) {
        // Generate the list of chunks we need to save
        List<LevelChunk> chunks = new ArrayList<>(chunksList.length());
        LongOpenHashSet seenChunkPositions = new LongOpenHashSet(chunksList.length());
        for (int i = 0; i < chunksList.length(); i++) {
            LevelChunk chunk = chunksList.get(i);
            if (chunk != null) {
                chunks.add(chunk);
                seenChunkPositions.add(chunk.getPos().pack());
            }
        }

        if (Flashback.isBobbyLoaded && Flashback.getConfig().recording.recordBobbyIntoReplay) {
            BobbyUtil.addBobbyChunks(clientChunkCache, chunks, seenChunkPositions);
        }

        if (Runtime.getRuntime().availableProcessors() <= 1) {
            List<ClientboundLevelChunkWithLightPacket> levelChunkPackets = new ArrayList<>();

            for (var chunk : chunks) {
                levelChunkPackets.add(new ClientboundLevelChunkWithLightPacket(chunk, level.getLightEngine(), null, null));
            }

            int centerX = localPlayer.getBlockX() >> 4;
            int centerZ = localPlayer.getBlockZ() >> 4;
            levelChunkPackets.sort(Comparator.comparingInt(task -> {
                int dx = task.x() - centerX;
                int dz = task.z() - centerZ;
                return dx*dx + dz*dz;
            }));

            gamePackets.addAll(levelChunkPackets);
        } else {
            try (ForkJoinPool pool = new ForkJoinPool()) {
                final class PositionedTask {
                    private final ChunkPos pos;
                    private final ForkJoinTask<ClientboundLevelChunkWithLightPacket> task;
                    private ClientboundLightUpdatePacketData lightData = null;

                    PositionedTask(ChunkPos pos, ForkJoinTask<ClientboundLevelChunkWithLightPacket> task) {
                        this.pos = pos;
                        this.task = task;
                    }
                }
                List<PositionedTask> levelChunkPacketTasks = new ArrayList<>();

                for (var chunk : chunks) {
                    var task = pool.submit(() -> new ClientboundLevelChunkWithLightPacket(chunk, level.getLightEngine(), new BitSet(), new BitSet()));
                    levelChunkPacketTasks.add(new PositionedTask(chunk.getPos(), task));
                }

                int centerX = localPlayer.getBlockX() >> 4;
                int centerZ = localPlayer.getBlockZ() >> 4;
                levelChunkPacketTasks.sort(Comparator.comparingInt(task -> {
                    int dx = task.pos.x() - centerX;
                    int dz = task.pos.z() - centerZ;
                    return dx*dx + dz*dz;
                }));

                // We get the light data on this thread to avoid slowdown due to synchronization
                for (PositionedTask positionedTask : levelChunkPacketTasks) {
                    positionedTask.lightData = new ClientboundLightUpdatePacketData(positionedTask.pos, level.getLightEngine(), null, null);
                }

                for (PositionedTask positionedTask : levelChunkPacketTasks) {
                    ClientboundLevelChunkWithLightPacket levelChunkWithLightPacket = positionedTask.task.join();
                    levelChunkWithLightPacket.lightData = positionedTask.lightData;
                    gamePackets.add(levelChunkWithLightPacket);
                }
            }
        }
    }

    public void writeCustomSnapshot(Consumer<Packet<? super ClientGamePacketListener>> consumer) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        if (com.moulberry.flashback.compat.ReplayOffgrid.loaded()) {
            com.moulberry.flashback.compat.ReplayOffgrid.writeSnapshot(level, payload -> consumer.accept(new ClientboundCustomPayloadPacket(payload)));
        }
        if (ReplayMapVolumes.loaded() || ReplayHorizon.loaded()) {
            consumer.accept(new ClientboundCustomPayloadPacket(FlashbackResetWorldOverlays.INSTANCE));
            ReplayMapVolumes.writeSnapshot(level, payload -> consumer.accept(new ClientboundCustomPayloadPacket(payload)));
            ReplayHorizon.writeSnapshot(payload -> consumer.accept(new ClientboundCustomPayloadPacket(payload)));
        }
        var environment = ReplayEnvironment.capture();
        if (environment != null) consumer.accept(new ClientboundCustomPayloadPacket(environment));
        this.lastEnvironment = environment;
    }

}
