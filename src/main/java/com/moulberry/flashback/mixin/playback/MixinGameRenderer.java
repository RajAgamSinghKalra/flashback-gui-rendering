package com.moulberry.flashback.mixin.playback;

import com.moulberry.flashback.ui.UiOverlayCapture;
import com.moulberry.flashback.visuals.RecordedCameraRenderState;
import com.moulberry.flashback.visuals.RecordedPlayerAnimation;
import com.moulberry.flashback.compat.CameraModCompatibility;
import com.moulberry.flashback.compat.ShoulderCrosshairState;
import com.moulberry.flashback.compat.CameraUnboundReplay;
import com.moulberry.flashback.compat.FirstPersonReplay;
import com.moulberry.flashback.compat.ReplaySkyState;
import com.moulberry.flashback.IrisShaderCompatibility;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.state.EditorState;
import com.moulberry.flashback.state.EditorStateManager;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Options;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.GameRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import com.moulberry.flashback.visuals.ReplayTextureClock;
import net.minecraft.world.level.GameType;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Objects;

@Mixin(GameRenderer.class)
public abstract class MixinGameRenderer {
    @com.llamalad7.mixinextras.injector.ModifyExpressionValue(method = "extractOptions", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/Options;getMenuBackgroundBlurriness()I"))
    private int flashback$useRecordedPreviewBlur(int liveRadius) {
        int recorded = com.moulberry.flashback.ui.UiOverlayPreview.blurRadius();
        return recorded > 0 ? recorded : liveRadius;
    }
    @Shadow
    @Final
    Minecraft minecraft;

    @Shadow @Final
    private GameRenderState gameRenderState;

    @Shadow @Final
    private GuiRenderer guiRenderer;

    @WrapOperation(method = "extractOptions", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Options;getCloudStatus()Lnet/minecraft/client/CloudStatus;"), require = 0)
    public CloudStatus extractOptions_getCloudStatus(Options instance, Operation<CloudStatus> original) {
        EditorState editorState = EditorStateManager.getCurrent();
        if (editorState != null && !editorState.replayVisuals.renderSky) {
            return CloudStatus.OFF;
        } else {
            return original.call(instance);
        }
    }

    @WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/render/GuiRenderer;render()V"))
    private void flashback$skipGuiDrawOnly(GuiRenderer guiRenderer, Operation<Void> original) {
        // Returning from GameRenderer.render here also bypasses GuiRenderer,
        // RenderBuffers and CrossFrameResourcePool endFrame cleanup. Keep those
        // lifecycle calls even when the GUI itself is omitted from the export.
        if (!Flashback.isExporting() || !Flashback.EXPORT_JOB.getSettings().noGui()) {
            original.call(guiRenderer);
        } else {
            // GuiRenderer.render normally clears the extracted GUI tree.
            this.gameRenderState.guiRenderState.reset();
        }
    }

    @WrapMethod(method = "render")
    private void flashback$restoreRecordedCameraRenderState(Operation<Void> original) {
        try (var sky = ReplaySkyState.prepare()) {
            UiOverlayCapture.beginFrame(this.minecraft.getDeltaTracker(), this.guiRenderer);
            ReplayTextureClock.updateReplayAtlases(this.minecraft);
            original.call();
            UiOverlayCapture.endFrame();
        } finally {
            RecordedCameraRenderState.endRenderFrame();
        }
    }

    @WrapMethod(method = "update")
    private void flashback$useRecordedSkyDuringCameraUpdate(DeltaTracker tracker, Operation<Void> original) {
        try (var sky = ReplaySkyState.prepare()) {
            original.call(tracker);
        }
    }

    @WrapMethod(method = "extract")
    private void flashback$useRecordedSkyDuringExtraction(DeltaTracker tracker, boolean renderLevel, Operation<Void> original) {
        com.moulberry.flashback.compat.SprezReplayTerrain.beforeFrame(this.minecraft);
        com.moulberry.flashback.compat.ReplayVillagerNews.update(this.minecraft);
        try (var sky = ReplaySkyState.prepare()) {
            original.call(tracker, renderLevel);
        }
    }

    @WrapMethod(method = "renderLevel")
    private void flashback$trackWorldAvatarSubmission(Operation<Void> original) {
        boolean previous = RecordedPlayerAnimation.setWorldRender(true);
        try {
            original.call();
        } finally {
            RecordedPlayerAnimation.setWorldRender(previous);
        }
    }

    @Inject(method = "update", at = @At("HEAD"))
    public void flashback$applyRecordedCameraOwnershipBeforeUpdate(DeltaTracker deltaTracker, CallbackInfo ci) {
        com.moulberry.flashback.compat.Mc2FoliageLighting.beforeFrame(this.minecraft);
        if (!Flashback.isInReplay()) {
            com.moulberry.flashback.compat.LivingWindReplay.capture();
            return;
        }

        com.moulberry.flashback.compat.LivingWindReplay.restore();
        float partialTick = deltaTracker.getGameTimeDeltaPartialTick(false);
        RecordedCameraRenderState.beginRenderFrame(partialTick);
        com.moulberry.flashback.compat.BetterCombatReplay.apply(this.minecraft, partialTick);
        var presentation = RecordedCameraRenderState.getPresentation();
        if (presentation != null && presentation.shoulder() != null) {
            ShoulderCrosshairState.restore(presentation.shoulder());
        }
    }

    @Inject(method = "extract", at = @At("RETURN"), order = 2100)
    private void flashback$finishCameraExtraction(DeltaTracker tracker, boolean renderLevel, CallbackInfo ci) {
        CameraRenderState camera = this.gameRenderState.levelRenderState.cameraRenderState;
        if (!renderLevel || camera == null || !camera.initialized) return;

        if (Flashback.RECORDER != null) {
            var mainCamera = this.minecraft.gameRenderer.mainCamera();
            if (mainCamera.entity() instanceof net.minecraft.client.player.AbstractClientPlayer actor) {
                com.moulberry.flashback.compat.BetterCombatReplay.captureFirstPerson(actor);
            }
            if (mainCamera.entity() != null) {
                var firstPerson = mainCamera.entity() instanceof net.minecraft.world.entity.LivingEntity actor
                    ? FirstPersonReplay.capture(actor, this.gameRenderState.levelRenderState.entityRenderStates,
                        camera.isFirstPerson && !mainCamera.isDetached()) : null;
                Flashback.RECORDER.trackCameraState(mainCamera, camera, this.gameRenderState.optionsRenderState.bobView,
                    tracker.getGameTimeDeltaPartialTick(false), tracker.getGameTimeDeltaPartialTick(true), firstPerson);
            }
        }
        var sample = RecordedCameraRenderState.getViewSample();
        if (sample == null || sample.renderedView() == null || camera.isPanoramicMode) return;

        var view = sample.renderedView();
        if (view.presentation() != null && view.presentation().unbound() != null) {
            var actor = RecordedCameraRenderState.getEffectiveCameraEntity();
            if (actor != null) {
                for (var state : this.gameRenderState.levelRenderState.entityRenderStates) {
                    if (state instanceof net.minecraft.client.renderer.entity.state.AvatarRenderState avatar && avatar.id == actor.getId()) {
                        CameraUnboundReplay.restoreOpacity(avatar, view.presentation().unbound());
                    }
                }
            }
        }
        camera.entityRenderState.bob = view.bob();
        camera.entityRenderState.backwardsInterpolatedWalkDistance = view.walkDistance();
        this.gameRenderState.optionsRenderState.bobView = view.bobView();
    }

    @Inject(method = "renderItemInHand", at = @At("HEAD"), cancellable = true)
    private void flashback$keepRecordedCinematicHandsHidden(CallbackInfo ci) {
        var sample = RecordedCameraRenderState.getViewSample();
        if (sample != null && sample.renderedView() != null && sample.renderedView().hideHand()) ci.cancel();
    }

    @WrapOperation(method = "renderItemInHand", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;getPlayerMode()Lnet/minecraft/world/level/GameType;"))
    public GameType getPlayerMode(MultiPlayerGameMode instance, Operation<GameType> original) {
        if (CameraModCompatibility.shouldDisableFlashbackHandSubstitution()) {
            return original.call(instance);
        }
        if (!IrisShaderCompatibility.shouldAllowVisualOverrides("first-person hand gamemode override")) {
            return original.call(instance);
        }
        AbstractClientPlayer spectatingPlayer = Flashback.getSpectatingPlayer();
        if (spectatingPlayer != null) {
            return Objects.requireNonNullElse(spectatingPlayer.gameMode(), GameType.SURVIVAL);
        }
        return original.call(instance);
    }

    @Inject(method = "tryTakeScreenshotIfNeeded", at = @At("HEAD"), cancellable = true)
    public void tryTakeScreenshotIfNeeded(CallbackInfo ci) {
        if (Flashback.isInReplay()) {
            ci.cancel();
        }
    }

    @Inject(method = "shouldRenderBlockOutline", at = @At("HEAD"), cancellable = true)
    public void shouldRenderBlockOutline(CallbackInfoReturnable<Boolean> cir) {
        if (Flashback.isInReplay()) {
            var cameraEntity = Minecraft.getInstance().getCameraEntity();
            if (cameraEntity == this.minecraft.player && cameraEntity.isSpectator()) {
                cir.setReturnValue(false);
            }
        }
    }

}
