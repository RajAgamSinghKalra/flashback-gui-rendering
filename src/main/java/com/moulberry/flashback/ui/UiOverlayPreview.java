package com.moulberry.flashback.ui;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.NativeImage;
import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.IrisAmdTdrSafeMode;
import com.moulberry.flashback.IrisShaderCompatibility;
import com.moulberry.flashback.editor.ui.ReplayUI;
import com.moulberry.flashback.playback.ReplayServer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.texture.DynamicTexture;
import org.jetbrains.annotations.Nullable;

public class UiOverlayPreview {

    private static @Nullable ReplayServer activeReplayServer;
    private static @Nullable UiOverlayPlayback playback;
    private static @Nullable DynamicTexture texture;
    private static @Nullable DynamicTexture beforeBlurTexture;
    private static int textureWidth;
    private static int textureHeight;
    private static @Nullable UiOverlayPlayback.PreviewFrame uploadedFrame;
    private static boolean uploadedWithBlur;

    public static int blurRadius() {
        ReplayServer replay = Flashback.getReplayServer();
        if (replay == null || Flashback.isExporting() || !ReplayUI.isActive() || !canPreviewBlur()) return 0;
        var playback = getOrCreatePlayback(replay);
        var frame = playback == null ? null : playback.previewFrame(replay.getPartialReplayTick());
        return frame == null || frame.sample() == null ? 0 : frame.sample().effectiveBlurRadius();
    }

    private static boolean canPreviewBlur() {
        var gui = Minecraft.getInstance().gui;
        return gui.screen() == null && gui.overlay() == null && !IrisShaderCompatibility.isActive();
    }

    public static void extract(GuiGraphicsExtractor guiGraphics) {
        ReplayServer replayServer = Flashback.getReplayServer();
        if (replayServer == null || Flashback.isExporting() || !ReplayUI.isActive()) {
            close();
            return;
        }
        if (!IrisShaderCompatibility.shouldAllowRecordedUiOverlayPreview("recorded UI overlay preview")) {
            close();
            return;
        }
        if (IrisAmdTdrSafeMode.isActive()) {
            IrisAmdTdrSafeMode.logUiOverlayPreviewCpuMode();
        }

        UiOverlayPlayback activePlayback = getOrCreatePlayback(replayServer);
        if (activePlayback == null) {
            return;
        }
        var frame = activePlayback.previewFrame(replayServer.getPartialReplayTick());
        if (frame == null) return;

        Minecraft minecraft = Minecraft.getInstance();
        RenderTarget mainTarget = minecraft.gameRenderer.mainRenderTarget();
        int width = mainTarget != null && mainTarget.width > 0 ? mainTarget.width : minecraft.getWindow().getWidth();
        int height = mainTarget != null && mainTarget.height > 0 ? mainTarget.height : minecraft.getWindow().getHeight();
        width = Math.max(1, width);
        height = Math.max(1, height);

        ensureTexture(width, height);
        if (texture == null) {
            return;
        }

        boolean blur = frame.sample() != null && frame.sample().effectiveBlurRadius() > 0 && canPreviewBlur();
        if (!frame.equals(uploadedFrame) || blur != uploadedWithBlur) {
            NativeImage pixels = texture.getPixels();
            pixels.fillRect(0, 0, width, height, 0x00000000);
            if (blur) {
                if (beforeBlurTexture == null) beforeBlurTexture = new DynamicTexture("flashback UI before blur", width, height, true);
                NativeImage beforePixels = beforeBlurTexture.getPixels();
                beforePixels.fillRect(0, 0, width, height, 0x00000000);
                activePlayback.compositePreviewBeforeBlur(beforePixels, frame);
                beforeBlurTexture.upload();
                activePlayback.compositePreviewAfterBlur(pixels, frame);
            } else {
                activePlayback.compositePreview(pixels, frame);
            }
            texture.upload();
            uploadedFrame = frame;
            uploadedWithBlur = blur;
        }

        guiGraphics.nextStratum();
        if (blur && beforeBlurTexture != null) {
            guiGraphics.blit(beforeBlurTexture.getTextureView(), beforeBlurTexture.getSampler(), 0, 0,
                guiGraphics.guiWidth(), guiGraphics.guiHeight(), 0.0f, 1.0f, 0.0f, 1.0f);
            guiGraphics.nextStratum();
            guiGraphics.blurBeforeThisStratum();
        }
        guiGraphics.blit(texture.getTextureView(), texture.getSampler(), 0, 0,
            guiGraphics.guiWidth(), guiGraphics.guiHeight(), 0.0f, 1.0f, 0.0f, 1.0f);
    }

    public static void close() {
        activeReplayServer = null;
        if (playback != null) {
            playback.close();
            playback = null;
        }
        if (texture != null) {
            texture.close();
            texture = null;
        }
        closeBeforeBlurTexture();
        textureWidth = 0;
        textureHeight = 0;
        uploadedFrame = null;
    }

    public static boolean shouldSuppressLiveGui() {
        ReplayServer replayServer = Flashback.getReplayServer();
        if (replayServer == null || Flashback.isExporting() || !ReplayUI.isActive()) {
            return false;
        }
        if (!IrisShaderCompatibility.shouldAllowRecordedUiLiveGuiSuppression("recorded UI live GUI suppression")) {
            return false;
        }

        UiOverlayPlayback activePlayback = getOrCreatePlayback(replayServer);
        return activePlayback != null && activePlayback.hasVisibleRecordedScreenOverlay(replayServer.getPartialReplayTick());
    }

    public static boolean shouldReplaceHud() {
        ReplayServer replayServer = Flashback.getReplayServer();
        if (replayServer == null || Flashback.isExporting() || !ReplayUI.isActive()) return false;
        if (!IrisShaderCompatibility.shouldAllowRecordedUiLiveGuiSuppression("recorded HUD preview")) return false;
        UiOverlayPlayback activePlayback = getOrCreatePlayback(replayServer);
        return activePlayback != null && activePlayback.includesRecordedHud(replayServer.getPartialReplayTick());
    }

    public static boolean shouldRestoreCameraOverlay() {
        ReplayServer replayServer = Flashback.getReplayServer();
        if (replayServer == null || Flashback.isExporting() || !ReplayUI.isActive()) return false;
        UiOverlayPlayback activePlayback = getOrCreatePlayback(replayServer);
        return activePlayback != null && activePlayback.hasVisibleRecordedHud(replayServer.getPartialReplayTick());
    }

    private static @Nullable UiOverlayPlayback getOrCreatePlayback(ReplayServer replayServer) {
        if (replayServer.getMetadata().uiOverlay == null) {
            if (activeReplayServer != replayServer) {
                close();
                activeReplayServer = replayServer;
                Flashback.LOGGER.warn("Replay has no recorded UI overlay metadata; preview/export can only show live replay HUD for this recording. Most likely recordUiOverlay was disabled when this replay was recorded, or no inventory/chat/container UI was opened.");
            }
            return null;
        }

        if (replayServer != activeReplayServer) {
            close();
            activeReplayServer = replayServer;
            playback = UiOverlayPlayback.fromReplay(replayServer);
        }
        return playback;
    }

    private static void ensureTexture(int width, int height) {
        if (texture != null && textureWidth == width && textureHeight == height) {
            return;
        }

        if (texture != null) {
            texture.close();
        }
        closeBeforeBlurTexture();
        texture = new DynamicTexture("flashback ui overlay preview", width, height, true);
        uploadedFrame = null;
        textureWidth = width;
        textureHeight = height;
    }

    private static void closeBeforeBlurTexture() {
        if (beforeBlurTexture != null) {
            beforeBlurTexture.close();
            beforeBlurTexture = null;
        }
    }
}
