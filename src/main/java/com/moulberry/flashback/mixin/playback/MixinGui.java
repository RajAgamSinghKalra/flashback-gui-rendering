package com.moulberry.flashback.mixin.playback;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.packet.CameraPresentation.Zoom;
import com.moulberry.flashback.ui.UiOverlayCapture;
import com.moulberry.flashback.ui.UiOverlayPreview;
import com.moulberry.flashback.visuals.RecordedCameraRenderState;
import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.util.ARGB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Gui.class)
public abstract class MixinGui {

    @ModifyVariable(method = "extractRenderState", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private boolean flashback$replaceLiveHud(boolean drawHud) {
        UiOverlayCapture.resetCachedHud();
        if (!drawHud) return false;
        if (Flashback.isExporting()) return !Flashback.EXPORT_JOB.shouldSuppressLiveGuiForUiOverlay();
        return !UiOverlayPreview.shouldReplaceHud();
    }

    @WrapOperation(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;applyCursor(Lcom/mojang/blaze3d/platform/Window;)V"))
    private void flashback$extractUiOverlayPreview(GuiGraphicsExtractor instance, Window window, Operation<Void> original) {
        var sample = RecordedCameraRenderState.getViewSample();
        var view = sample == null ? null : sample.renderedView();
        var zoom = view == null || view.presentation() == null ? null : view.presentation().zoom();
        if (zoom != null && zoom.overlay() == Zoom.VIGNETTE && zoom.texture() != null && !view.hideHud()
            && (Flashback.isExporting() ? Flashback.EXPORT_JOB.shouldRestoreCameraOverlay() : UiOverlayPreview.shouldRestoreCameraOverlay())) {
            // The multiplicative vignette needs the scene as its destination.
            // A transparent capture target cannot represent it as an alpha layer.
            int width = instance.guiWidth();
            int height = instance.guiHeight();
            float fade = zoom.amount();
            instance.blit(RenderPipelines.VIGNETTE, zoom.texture(), 0, 0, 0f, 0f, width, height, width, height,
                ARGB.colorFromFloat(1f, fade, fade, fade));
        }
        UiOverlayPreview.extract(instance);
        original.call(instance, window);
    }
}
