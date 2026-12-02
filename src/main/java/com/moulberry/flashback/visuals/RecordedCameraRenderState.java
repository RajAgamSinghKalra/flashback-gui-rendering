package com.moulberry.flashback.visuals;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.compat.CameraModCompatibility;
import com.moulberry.flashback.packet.FlashbackCameraState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

public class RecordedCameraRenderState {

    private static @Nullable Scope activeScope = null;
    private static int lastSeekGeneration = -1;
    private static int cameraEntitySubmitCount = 0;
    private static @Nullable FlashbackCameraState.Sample viewSample;
    private static boolean frameStarted;

    public static void beginRenderFrame(float partialTick) {
        endRenderFrame();
        if (!Flashback.isInReplay()) return;
        frameStarted = true;

        FlashbackCameraState.Sample sample = CameraStateHandler.getRecordedSample(partialTick);
        if (sample == null) return;
        boolean recordedView = CameraStateHandler.shouldUseRecordedView();
        Entity entity = CameraStateHandler.resolveCameraEntity(sample);

        if (recordedView) {
            viewSample = sample;
            CameraStateHandler.applyCameraType(sample);
            Minecraft minecraft = Minecraft.getInstance();
            if (entity != null && minecraft.getCameraEntity() != entity) minecraft.setCameraEntity(entity);
        }
        if (entity == null) return;

        var server = Flashback.getReplayServer();
        if (server != null && lastSeekGeneration != server.getSeekGeneration()) {
            lastSeekGeneration = server.getSeekGeneration();
            CameraModCompatibility.resetRealCameraSmoothing("recorded camera discontinuity");
        }
        if (recordedView || sample.hasEntityPose()) {
            activeScope = new Scope(entity);
            CameraStateHandler.applyRecordedEntityPose(sample, entity);
        }
        CameraModStateHandler.applyForEntity(entity, partialTick, sample);
    }

    public static @Nullable FlashbackCameraState.Sample getViewSample() {
        return viewSample;
    }

    public static @Nullable com.moulberry.flashback.packet.CameraPresentation getPresentation() {
        return viewSample == null || viewSample.renderedView() == null ? null : viewSample.renderedView().presentation();
    }

    public static void beginEntitySubmission() {
        cameraEntitySubmitCount = 0;
    }

    public static boolean isRecordedAvatar(Entity entity) {
        if (!(entity instanceof RemotePlayer)) return false;
        if (activeScope != null && activeScope.entity == entity) return true;
        var server = Flashback.getReplayServer();
        return server != null && entity.getId() == server.getLocalPlayerId();
    }

    public static void ensureRenderFrame(float partialTick) {
        if (!frameStarted) beginRenderFrame(partialTick);
    }

    public static void endRenderFrame() {
        frameStarted = false;
        viewSample = null;
        if (activeScope != null) {
            activeScope.restore();
            activeScope = null;
        }
        cameraEntitySubmitCount = 0;
    }

    public static @Nullable Entity getEffectiveCameraEntity() {
        if (viewSample != null && activeScope != null && !activeScope.entity.isRemoved()) {
            return activeScope.entity;
        }
        return Minecraft.getInstance().getCameraEntity();
    }

    public static boolean shouldSubmitEntityRenderState(EntityRenderState renderState, boolean firstPerson) {
        if (!Flashback.isInReplay()) {
            return true;
        }

        if (!firstPerson) {
            return true;
        }

        Entity cameraEntity = getEffectiveCameraEntity();
        if (cameraEntity == null) {
            return true;
        }

        if (!(renderState instanceof AvatarRenderState avatarRenderState) || avatarRenderState.id != cameraEntity.getId()) {
            return true;
        }

        if (CameraModCompatibility.isRealCameraRendering()) {
            return false;
        }

        if (CameraModCompatibility.isFirstPersonModelCameraRenderState(renderState)) {
            cameraEntitySubmitCount += 1;
            return cameraEntitySubmitCount == 1;
        }

        return false;
    }

    public static void reset() {
        endRenderFrame();
        lastSeekGeneration = -1;
    }

    private static class Scope {
        private final Entity entity;
        private final double x;
        private final double y;
        private final double z;
        private final double xo;
        private final double yo;
        private final double zo;
        private final double xOld;
        private final double yOld;
        private final double zOld;
        private final float yRot;
        private final float xRot;
        private final float yRotO;
        private final float xRotO;
        private final boolean living;
        private final float yHeadRot;
        private final float yHeadRotO;
        private final float yBodyRot;
        private final float yBodyRotO;
        private final int lerpHeadSteps;

        private Scope(Entity entity) {
            this.entity = entity;
            this.x = entity.getX();
            this.y = entity.getY();
            this.z = entity.getZ();
            this.xo = entity.xo;
            this.yo = entity.yo;
            this.zo = entity.zo;
            this.xOld = entity.xOld;
            this.yOld = entity.yOld;
            this.zOld = entity.zOld;
            this.yRot = entity.getYRot();
            this.xRot = entity.getXRot();
            this.yRotO = entity.yRotO;
            this.xRotO = entity.xRotO;
            if (entity instanceof LivingEntity livingEntity) {
                this.living = true;
                this.yHeadRot = livingEntity.yHeadRot;
                this.yHeadRotO = livingEntity.yHeadRotO;
                this.yBodyRot = livingEntity.yBodyRot;
                this.yBodyRotO = livingEntity.yBodyRotO;
                this.lerpHeadSteps = livingEntity.lerpHeadSteps;
            } else {
                this.living = false;
                this.yHeadRot = 0.0f;
                this.yHeadRotO = 0.0f;
                this.yBodyRot = 0.0f;
                this.yBodyRotO = 0.0f;
                this.lerpHeadSteps = 0;
            }
        }

        private void restore() {
            if (this.entity.isRemoved()) {
                return;
            }

            this.entity.snapTo(this.x, this.y, this.z, this.yRot, this.xRot);
            this.entity.xo = this.xo;
            this.entity.yo = this.yo;
            this.entity.zo = this.zo;
            this.entity.xOld = this.xOld;
            this.entity.yOld = this.yOld;
            this.entity.zOld = this.zOld;
            this.entity.yRotO = this.yRotO;
            this.entity.xRotO = this.xRotO;
            this.entity.setYRot(this.yRot);
            this.entity.setXRot(this.xRot);
            if (this.living && this.entity instanceof LivingEntity livingEntity) {
                livingEntity.setYHeadRot(this.yHeadRot);
                livingEntity.setYBodyRot(this.yBodyRot);
                livingEntity.yHeadRotO = this.yHeadRotO;
                livingEntity.yBodyRotO = this.yBodyRotO;
                livingEntity.lerpHeadSteps = this.lerpHeadSteps;
            }
        }
    }
}
