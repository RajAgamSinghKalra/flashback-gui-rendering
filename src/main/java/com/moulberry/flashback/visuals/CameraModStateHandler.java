package com.moulberry.flashback.visuals;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.compat.CameraModCompatibility;
import com.moulberry.flashback.packet.FlashbackCameraModState;
import com.moulberry.flashback.packet.FlashbackCameraState;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.moulberry.flashback.io.ReplayCameraTracks;
import java.util.UUID;

public class CameraModStateHandler {

    private static boolean loggedDirectDoABarrelRollState = false;
    private static boolean loggedQuaternionDoABarrelRollFallback = false;
    private static boolean loggedMissingDoABarrelRollState = false;
    private static double lastTimingWarningTime = Double.NEGATIVE_INFINITY;

    public static void tick() {
        if (!Flashback.isInReplay()) reset();
    }

    public static void applyForCameraEntity(float partialTick, @Nullable FlashbackCameraState.Sample cameraSample) {
        if (!Flashback.isInReplay() || cameraSample == null || !CameraModCompatibility.isDoABarrelRollLoaded()) {
            return;
        }

        Entity entity = Minecraft.getInstance().getCameraEntity();
        if (entity == null || !CameraModCompatibility.hasDoABarrelRollState(entity)) {
            return;
        }

        SelectedDoABarrelRollState selectedState = selectDoABarrelRollState(entity.getUUID(), partialTick);
        if (selectedState != null) {
            if (CameraModCompatibility.applyDoABarrelRollState(entity, selectedState.rolling(), selectedState.roll(), selectedState.prevRoll(), partialTick)) {
                logDirectDoABarrelRollStateOnce(selectedState);
            }
            return;
        }

        CameraModCompatibility.DoABarrelRollState fallbackState = deriveDoABarrelRollStateFromCameraSample(cameraSample);
        if (fallbackState != null) {
            if (!loggedMissingDoABarrelRollState) {
                loggedMissingDoABarrelRollState = true;
                Flashback.LOGGER.warn("Flashback replay has camera-state samples from Do a Barrel Roll but no nearby camera-mod-state sample. Using quaternion-derived DABR roll fallback; old recordings may not reproduce third-person player roll exactly.");
            }
            if (CameraModCompatibility.applyDoABarrelRollState(entity, fallbackState.rolling(), fallbackState.roll(), partialTick)) {
                logQuaternionDoABarrelRollFallbackOnce(fallbackState);
            }
        }
    }

    private static @Nullable SelectedDoABarrelRollState selectDoABarrelRollState(UUID entityUuid, float partialTick) {
        var server = Flashback.getReplayServer();
        if (server == null) return null;
        double sampleTime = CameraStateHandler.currentReplaySampleTime(partialTick);
        var samples = server.getCameraTracks(sampleTime).mods();
        int next = ReplayCameraTracks.upperBound(samples, sampleTime, FlashbackCameraModState.Sample::sampleTime);
        FlashbackCameraModState.Sample floor = null;
        FlashbackCameraModState.Sample ceil = null;
        for (int i = next - 1; i >= 0 && sampleTime - samples.get(i).sampleTime() <= 1.0; i--) {
            var sample = samples.get(i);
            if (matches(sample, entityUuid)) {
                floor = sample;
                break;
            }
        }
        if (floor == null) return null;
        for (int i = next; i < samples.size() && samples.get(i).sampleTime() - sampleTime <= 1.0; i++) {
            var sample = samples.get(i);
            if (matches(sample, entityUuid)) {
                ceil = sample;
                break;
            }
        }
        if (ceil == null || floor.doABarrelRollRolling() != ceil.doABarrelRollRolling()) ceil = floor;

        double age = Math.min(Math.abs(sampleTime - floor.sampleTime()), Math.abs(ceil.sampleTime() - sampleTime));
        double gap = Math.abs(ceil.sampleTime() - floor.sampleTime());
        logSelectedSampleTiming(sampleTime, age, gap);

        if (floor == ceil || floor.sampleTime() == ceil.sampleTime()) {
            return new SelectedDoABarrelRollState(floor.doABarrelRollRolling(), floor.doABarrelRollRoll(), floor.doABarrelRollPrevRoll(), age, gap);
        }

        float amount = Mth.clamp((float)((sampleTime - floor.sampleTime()) / (ceil.sampleTime() - floor.sampleTime())), 0.0f, 1.0f);
        boolean rolling = amount < 0.5f ? floor.doABarrelRollRolling() : ceil.doABarrelRollRolling();
        float roll = Mth.rotLerp(amount, floor.doABarrelRollRoll(), ceil.doABarrelRollRoll());
        float prevRoll = Mth.rotLerp(amount, floor.doABarrelRollPrevRoll(), ceil.doABarrelRollPrevRoll());
        return new SelectedDoABarrelRollState(rolling, rolling ? roll : 0.0f, rolling ? prevRoll : 0.0f, age, gap);
    }

    private static @Nullable CameraModCompatibility.DoABarrelRollState deriveDoABarrelRollStateFromCameraSample(FlashbackCameraState.Sample cameraSample) {
        if ((cameraSample.compatibilityFlags() & CameraModCompatibility.FLAG_DO_A_BARREL_ROLL) == 0) {
            return null;
        }

        Vector3f euler = new Quaternionf(cameraSample.qx(), cameraSample.qy(), cameraSample.qz(), cameraSample.qw())
            .getEulerAnglesYXZ(new Vector3f());
        float roll = Mth.wrapDegrees((float)-Math.toDegrees(euler.z));
        if (!Float.isFinite(roll)) {
            return null;
        }

        return new CameraModCompatibility.DoABarrelRollState(Math.abs(roll) > 0.1f, roll, roll);
    }

    private static boolean matches(FlashbackCameraModState.Sample sample, UUID entityUuid) {
        return entityUuid.equals(sample.entityUuid())
            && (sample.compatibilityFlags() & CameraModCompatibility.FLAG_DO_A_BARREL_ROLL) != 0;
    }

    private static void reset() {
        loggedDirectDoABarrelRollState = false;
        loggedQuaternionDoABarrelRollFallback = false;
        loggedMissingDoABarrelRollState = false;
        lastTimingWarningTime = Double.NEGATIVE_INFINITY;
    }

    private static void logSelectedSampleTiming(double sampleTime, double age, double gap) {
        if ((age > 0.75 || gap > 0.75) && sampleTime - lastTimingWarningTime > 20.0) {
            lastTimingWarningTime = sampleTime;
            Flashback.LOGGER.warn(
                "Flashback camera-mod-state playback timing warning: sampleTime={}, selectedAge={} ticks, surroundingGap={} ticks",
                String.format("%.3f", sampleTime),
                String.format("%.3f", age),
                String.format("%.3f", gap)
            );
        }
    }

    private static void logDirectDoABarrelRollStateOnce(SelectedDoABarrelRollState selectedState) {
        if (loggedDirectDoABarrelRollState) {
            return;
        }
        loggedDirectDoABarrelRollState = true;
        Flashback.LOGGER.info(
            "Flashback camera-mod source: DIRECT_DO_A_BARREL_ROLL_STATE. rolling={}, prevRoll={}, roll={}",
            selectedState.rolling(),
            String.format("%.3f", selectedState.prevRoll()),
            String.format("%.3f", selectedState.roll())
        );
    }

    private static void logQuaternionDoABarrelRollFallbackOnce(CameraModCompatibility.DoABarrelRollState fallbackState) {
        if (loggedQuaternionDoABarrelRollFallback) {
            return;
        }
        loggedQuaternionDoABarrelRollFallback = true;
        Flashback.LOGGER.warn(
            "Flashback camera-mod source: QUATERNION_DERIVED_DO_A_BARREL_ROLL_STATE. rolling={}, roll={}",
            fallbackState.rolling(),
            String.format("%.3f", fallbackState.roll())
        );
    }

    private record SelectedDoABarrelRollState(boolean rolling, float roll, float prevRoll, double age, double gap) {
    }
}
