package com.moulberry.flashback.visuals;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.compat.CameraModCompatibility;
import com.moulberry.flashback.editor.ui.ReplayUI;
import com.moulberry.flashback.packet.FlashbackCameraState;
import com.moulberry.flashback.playback.ReplayServer;
import com.moulberry.flashback.state.EditorStateManager;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.joml.Vector3f;
import org.joml.Vector2f;
import org.joml.Vector3d;

import java.util.Objects;
import com.moulberry.flashback.io.ReplayCameraTracks;

public class CameraStateHandler {

    private static boolean exportCameraKeyframed = false;
    private static boolean previewCameraKeyframed = false;
    private static boolean loggedRecordedCameraState = false;
    private static boolean loggedMissingRecordedCameraState = false;
    private static double lastTimingWarningTime = Double.NEGATIVE_INFINITY;

    public static void tick() {
        if (!Flashback.isInReplay()) reset();
    }

    public static void setExportCameraKeyframed(boolean keyframed) {
        exportCameraKeyframed = keyframed;
    }

    public static void setPreviewCameraKeyframed(boolean keyframed) {
        previewCameraKeyframed = keyframed;
    }

    public static @Nullable FlashbackCameraState.Sample getRecordedSample(float partialTick) {
        if (!Flashback.isInReplay()) {
            return null;
        }
        FlashbackCameraState.Sample sample = getInterpolatedSample(partialTick);
        if (sample != null) {
            logRecordedCameraStateOnce();
        }
        return sample;
    }

    public static boolean hasRecordedCameraTrack() {
        var server = Flashback.getReplayServer();
        return server != null && !server.getCameraTracks(currentReplaySampleTime(0.0f)).camera().isEmpty();
    }

    public static float getEditedFov() {
        var export = Flashback.EXPORT_JOB;
        var state = export != null && export.isRunning() ? export.getSettings().editorState() : EditorStateManager.getCurrent();
        if (state == null || !state.replayVisuals.overrideFov) return Float.NaN;
        float fov = state.replayVisuals.overrideFovAmount;
        return Float.isFinite(fov) && fov > 0f && fov < 180f ? fov : Float.NaN;
    }

    public static double currentReplaySampleTime(float partialTick) {
        if (Flashback.EXPORT_JOB != null) {
            return Flashback.EXPORT_JOB.getSettings().startTick() + Flashback.EXPORT_JOB.getCurrentTickDouble();
        }

        ReplayServer replayServer = Flashback.getReplayServer();
        if (replayServer != null) {
            return replayServer.getPartialReplayTick();
        }

        return partialTick;
    }

    private static @Nullable FlashbackCameraState.Sample getInterpolatedSample(float partialTick) {
        return getInterpolatedSample(currentReplaySampleTime(partialTick), partialTick);
    }

    public static @Nullable FlashbackCameraState.Sample getRecordedWeatherCamera() {
        var replay = Flashback.getReplayServer();
        if (replay == null || !shouldUseRecordedView()) return null;
        return getInterpolatedSample(replay.getReplayTick(), 0f);
    }

    public static @Nullable net.minecraft.world.phys.Vec3 getRecordedViewPosition(double time) {
        var sample = getInterpolatedSample(time, 0f);
        if (sample == null || !Double.isFinite(sample.x()) || !Double.isFinite(sample.y()) || !Double.isFinite(sample.z())
            || Math.abs(sample.x()) >= 30_000_000 || Math.abs(sample.z()) >= 30_000_000 || Math.abs(sample.y()) >= 20_000_000) {
            return null;
        }
        return new net.minecraft.world.phys.Vec3(sample.x(), sample.y(), sample.z());
    }

    private static @Nullable FlashbackCameraState.Sample getInterpolatedSample(double sampleTime, float partialTick) {

        var server = Flashback.getReplayServer();
        if (server == null) return null;
        var samples = server.getCameraTracks(sampleTime).camera();
        if (samples.isEmpty()) {
            logMissingRecordedCameraStateOnce();
            return null;
        }

        int next = ReplayCameraTracks.upperBound(samples, sampleTime, FlashbackCameraState.Sample::sampleTime);
        var floor = next > 0 ? samples.get(next - 1) : null;
        var ceil = next < samples.size() ? samples.get(next) : null;
        if (floor != null && floor.sampleTime() == sampleTime) return floor.atTime(sampleTime, partialTick);
        if (floor == null || ceil == null) {
            var endpoint = floor == null ? ceil : floor;
            return endpoint.atTime(sampleTime, partialTick);
        }
        logSelectedSampleTiming(sampleTime, floor, ceil);
        boolean continuous = sameCameraSegment(floor, ceil);
        // Shader-heavy recordings can have several ticks between rendered camera samples.
        // Preserve a continuous view across those gaps so export never falls back to
        // the editor's camera inside the avatar.
        if (!continuous || ceil.sampleTime() - floor.sampleTime() > 6.0) return floor.atTime(sampleTime, partialTick);

        float amount = (float) ((sampleTime - floor.sampleTime()) / (ceil.sampleTime() - floor.sampleTime()));
        var modeSample = floor;
        Quaternionf rotation = new Quaternionf(floor.qx(), floor.qy(), floor.qz(), floor.qw())
            .slerp(new Quaternionf(ceil.qx(), ceil.qy(), ceil.qz(), ceil.qw()), amount);
        boolean hasEntityPose = floor.hasEntityPose() && ceil.hasEntityPose();
        double entityX = hasEntityPose ? Mth.lerp(amount, floor.entityX(), ceil.entityX()) : modeSample.entityX();
        double entityY = hasEntityPose ? Mth.lerp(amount, floor.entityY(), ceil.entityY()) : modeSample.entityY();
        double entityZ = hasEntityPose ? Mth.lerp(amount, floor.entityZ(), ceil.entityZ()) : modeSample.entityZ();
        float entityYaw = hasEntityPose ? Mth.rotLerp(amount, floor.entityYaw(), ceil.entityYaw()) : modeSample.entityYaw();
        float entityPitch = hasEntityPose ? Mth.rotLerp(amount, floor.entityPitch(), ceil.entityPitch()) : modeSample.entityPitch();
        float entityHeadYaw = hasEntityPose ? Mth.rotLerp(amount, floor.entityHeadYaw(), ceil.entityHeadYaw()) : modeSample.entityHeadYaw();
        float entityBodyYaw = hasEntityPose && Float.isFinite(floor.entityBodyYaw()) && Float.isFinite(ceil.entityBodyYaw())
            ? Mth.rotLerp(amount, floor.entityBodyYaw(), ceil.entityBodyYaw())
            : modeSample.entityBodyYaw();

        return new FlashbackCameraState.Sample(
            partialTick,
            sampleTime,
            modeSample.cameraType(),
            modeSample.detached(),
            modeSample.cameraEntityUuid(),
            Mth.lerp(amount, floor.x(), ceil.x()),
            Mth.lerp(amount, floor.y(), ceil.y()),
            Mth.lerp(amount, floor.z(), ceil.z()),
            rotation.x,
            rotation.y,
            rotation.z,
            rotation.w,
            Mth.lerp(amount, floor.fov(), ceil.fov()),
            modeSample.compatibilityFlags(),
            hasEntityPose,
            entityX,
            entityY,
            entityZ,
            entityYaw,
            entityPitch,
            entityHeadYaw,
            entityBodyYaw,
            interpolateRenderedView(floor.renderedView(), ceil.renderedView(), amount)
        );
    }

    private static FlashbackCameraState.@Nullable RenderedView interpolateRenderedView(
        FlashbackCameraState.@Nullable RenderedView a, FlashbackCameraState.@Nullable RenderedView b, float amount
    ) {
        if (a == null || b == null) return a;
        return new FlashbackCameraState.RenderedView(Mth.rotLerp(amount, a.yaw(), b.yaw()),
            Mth.lerp(amount, a.pitch(), b.pitch()), Mth.lerp(amount, a.hudFov(), b.hudFov()),
            Mth.lerp(amount, a.bob(), b.bob()), Mth.lerp(amount, a.walkDistance(), b.walkDistance()),
            a.firstPerson(), a.bobView(), a.hideHud(), a.hideHand(),
            Mth.lerp(amount, a.letterbox(), b.letterbox()), a.cinematicTake(),
            a.presentation() == null ? null : a.presentation().interpolate(b.presentation(), amount));
    }

    private static boolean sameCameraSegment(FlashbackCameraState.Sample left, FlashbackCameraState.Sample right) {
        double dx = left.x() - right.x();
        double dy = left.y() - right.y();
        double dz = left.z() - right.z();
        var a = left.renderedView();
        var b = right.renderedView();
        return (a == null || b == null || a.cinematicTake() == b.cinematicTake() && a.firstPerson() == b.firstPerson()
            && sameCameraDimension(a, b))
            && Objects.equals(left.cameraEntityUuid(), right.cameraEntityUuid())
            && left.cameraType() == right.cameraType() && left.detached() == right.detached()
            && left.compatibilityFlags() == right.compatibilityFlags()
            && dx * dx + dy * dy + dz * dz < 256.0;
    }

    private static boolean sameCameraDimension(FlashbackCameraState.RenderedView left, FlashbackCameraState.RenderedView right) {
        var a = left.presentation() == null ? null : left.presentation().dimension();
        var b = right.presentation() == null ? null : right.presentation().dimension();
        return a == null || b == null || a.equals(b);
    }

    public static void applyCameraType(FlashbackCameraState.Sample sample) {
        CameraType[] values = CameraType.values();
        if (sample.cameraType() < 0 || sample.cameraType() >= values.length) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        CameraType cameraType = values[sample.cameraType()];
        if (cameraType.isFirstPerson() && sample.detached()) {
            cameraType = CameraType.THIRD_PERSON_BACK;
        }
        if (minecraft.options.getCameraType() != cameraType) {
            minecraft.options.setCameraType(cameraType);
        }
    }

    public static @Nullable Entity resolveCameraEntity(FlashbackCameraState.Sample sample) {
        if (sample.cameraEntityUuid() == null) {
            return null;
        }

        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null) {
            return null;
        }

        Entity entity = level.getEntities().get(sample.cameraEntityUuid());
        if (entity == null || entity.isRemoved()) {
            return null;
        }

        return entity;
    }

    public static void applyRecordedEntityPose(FlashbackCameraState.Sample sample, @Nullable Entity entity) {
        // A detached camera is normal for Minecraft's third-person views. Its
        // sample still contains the tracked player's pose; skipping that pose
        // leaves the camera at the recorded position but the avatar at a
        // stale post-seek/interpolated position, often outside the frame.
        if (entity == null || entity.isPassenger()) {
            return;
        }

        double x;
        double y;
        double z;
        float yaw;
        float pitch;
        float headYaw;
        float bodyYaw;

        if (sample.hasEntityPose()) {
            x = sample.entityX();
            y = sample.entityY();
            z = sample.entityZ();
            yaw = sample.entityYaw();
            pitch = sample.entityPitch();
            headYaw = sample.entityHeadYaw();
            bodyYaw = sample.entityBodyYaw();
        } else {
            Vector3d accuratePosition = AccurateEntityPositionHandler.getAccuratePosition(entity, sample.partialTick());
            Vector2f accurateRotation = AccurateEntityPositionHandler.getAccurateRotation(entity, sample.partialTick());
            if (accuratePosition != null && accurateRotation != null) {
                x = accuratePosition.x;
                y = accuratePosition.y;
                z = accuratePosition.z;
                pitch = accurateRotation.x;
                yaw = accurateRotation.y;
                headYaw = yaw;
                bodyYaw = yaw;
            } else if (!CameraModCompatibility.isFirstPersonModelLoaded() && !CameraModCompatibility.isRealCameraLoaded()) {
                CameraType[] values = CameraType.values();
                if (sample.cameraType() < 0 || sample.cameraType() >= values.length || !values[sample.cameraType()].isFirstPerson()) {
                    return;
                }

                Vector3f euler = rotationFromSample(sample).getEulerAnglesYXZ(new Vector3f());
                pitch = Mth.wrapDegrees(-(float) Math.toDegrees(euler.x));
                yaw = Mth.wrapDegrees(180.0f - (float) Math.toDegrees(euler.y));
                headYaw = yaw;
                bodyYaw = yaw;
                x = sample.x();
                y = sample.y() - entity.getEyeHeight();
                z = sample.z();
            } else {
                return;
            }
        }

        entity.snapTo(x, y, z, yaw, pitch);
        entity.xo = x;
        entity.yo = y;
        entity.zo = z;
        entity.xOld = x;
        entity.yOld = y;
        entity.zOld = z;
        entity.yRotO = yaw;
        entity.xRotO = pitch;
        entity.setYRot(yaw);
        entity.setXRot(pitch);
        if (entity instanceof LivingEntity livingEntity) {
            livingEntity.setYHeadRot(headYaw);
            if (Float.isFinite(bodyYaw)) {
                livingEntity.setYBodyRot(bodyYaw);
            }
            livingEntity.lerpHeadSteps = 0;
            livingEntity.yHeadRotO = livingEntity.yHeadRot;
            livingEntity.yBodyRotO = livingEntity.yBodyRot;
            livingEntity.yRotO = livingEntity.getYRot();
            livingEntity.xRotO = livingEntity.getXRot();
        }
    }

    public static Quaternionf rotationFromSample(FlashbackCameraState.Sample sample) {
        return new Quaternionf(sample.qx(), sample.qy(), sample.qz(), sample.qw());
    }

    public static FlashbackCameraState.Sample createSample(float partialTick, double sampleTime,
                                                          CameraType cameraType, boolean detached,
                                                          @Nullable Entity cameraEntity,
                                                          double x, double y, double z,
                                                          Quaternionfc rotation, float fov, FlashbackCameraState.@Nullable RenderedView view) {
        boolean hasEntityPose = cameraEntity != null;
        double entityX = hasEntityPose ? Mth.lerp(partialTick, cameraEntity.xo, cameraEntity.getX()) : 0.0;
        double entityY = hasEntityPose ? Mth.lerp(partialTick, cameraEntity.yo, cameraEntity.getY()) : 0.0;
        double entityZ = hasEntityPose ? Mth.lerp(partialTick, cameraEntity.zo, cameraEntity.getZ()) : 0.0;
        float entityYaw = hasEntityPose ? cameraEntity.getViewYRot(partialTick) : 0.0f;
        float entityPitch = hasEntityPose ? cameraEntity.getViewXRot(partialTick) : 0.0f;
        float entityHeadYaw = entityYaw;
        float entityBodyYaw = entityYaw;
        if (cameraEntity instanceof LivingEntity livingEntity) {
            entityHeadYaw = Mth.rotLerp(partialTick, livingEntity.yHeadRotO, livingEntity.yHeadRot);
            entityBodyYaw = Mth.rotLerp(partialTick, livingEntity.yBodyRotO, livingEntity.yBodyRot);
        }

        return new FlashbackCameraState.Sample(
            partialTick,
            sampleTime,
            cameraType.ordinal(),
            detached,
            cameraEntity == null ? null : cameraEntity.getUUID(),
            x,
            y,
            z,
            rotation.x(),
            rotation.y(),
            rotation.z(),
            rotation.w(),
            fov,
            CameraModCompatibility.currentCompatibilityFlags(),
            hasEntityPose,
            entityX,
            entityY,
            entityZ,
            entityYaw,
            entityPitch,
            entityHeadYaw,
            entityBodyYaw,
            view
        );
    }

    public static boolean shouldUseRecordedView() {
        if (!Flashback.isInReplay()) {
            return false;
        }
        if (Flashback.isExporting()) {
            return !exportCameraKeyframed;
        }
        return !previewCameraKeyframed && !isPreviewCameraMoving();
    }

    public static boolean isPreviewCameraMoving() {
        return !Flashback.isExporting() && ReplayUI.isActive() && ReplayUI.isMovingCamera();
    }

    private static void reset() {
        exportCameraKeyframed = false;
        previewCameraKeyframed = false;
        loggedRecordedCameraState = false;
        loggedMissingRecordedCameraState = false;
        lastTimingWarningTime = Double.NEGATIVE_INFINITY;
        CameraModCompatibility.resetLogging();
        RecordedCameraRenderState.reset();
    }

    private static void logSelectedSampleTiming(double sampleTime, FlashbackCameraState.Sample floor, FlashbackCameraState.Sample ceil) {
        double age = Math.min(Math.abs(sampleTime - floor.sampleTime()), Math.abs(ceil.sampleTime() - sampleTime));
        double gap = Math.abs(ceil.sampleTime() - floor.sampleTime());
        if ((age > 0.75 || gap > 0.75) && sampleTime - lastTimingWarningTime > 20.0) {
            lastTimingWarningTime = sampleTime;
            Flashback.LOGGER.warn(
                "Flashback camera-state playback timing warning: sampleTime={}, selectedAge={} ticks, surroundingGap={} ticks",
                String.format("%.3f", sampleTime),
                String.format("%.3f", age),
                String.format("%.3f", gap)
            );
        }
    }

    private static void logMissingRecordedCameraStateOnce() {
        if (!loggedMissingRecordedCameraState && Flashback.isExporting()) {
            loggedMissingRecordedCameraState = true;
            Flashback.LOGGER.warn("Flashback camera source: LIVE_SPECTATE_FOLLOW. This replay has no recorded camera-state stream, so F5/camera-mod perspective changes cannot be reconstructed exactly. cameraMods={}", CameraModCompatibility.loadedCameraMods());
        }
    }

    private static void logRecordedCameraStateOnce() {
        if (loggedRecordedCameraState) {
            return;
        }
        loggedRecordedCameraState = true;
        Flashback.LOGGER.info("Flashback camera source: indexed recording. cameraMods={}", CameraModCompatibility.loadedCameraMods());
    }
}
