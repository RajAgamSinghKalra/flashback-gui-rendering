package com.moulberry.flashback.mixin.playback;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.moulberry.flashback.compat.FlashbackMixinPlugin;
import com.moulberry.flashback.compat.SharedCameraCrosshair;
import com.moulberry.flashback.packet.CameraPresentation.Shoulder;
import com.moulberry.flashback.packet.CameraPresentation.Zoom;
import com.moulberry.flashback.visuals.RecordedCameraRenderState;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Hud.class)
public abstract class MixinHudCamera {
    @Invoker("extractChat")
    protected abstract void flashback$extractRecordedPassiveChat(GuiGraphicsExtractor graphics, DeltaTracker tracker);

    @WrapMethod(method = "extractRenderState")
    private void flashback$recordedCinematicHud(GuiGraphicsExtractor graphics, DeltaTracker tracker, Operation<Void> original) {
        var sample = RecordedCameraRenderState.getViewSample();
        var view = sample == null ? null : sample.renderedView();
        if (view == null || !view.hideHud()) {
            Zoom zoom = view == null || view.presentation() == null ? null : view.presentation().zoom();
            if (zoom == null) {
                original.call(graphics, tracker);
            } else {
                flashback$drawZoomOverlay(graphics, zoom);
                graphics.pose().pushMatrix();
                try {
                    float scale = zoom.hudScale();
                    graphics.pose().translate(graphics.guiWidth() * (1f - scale) / 2f, graphics.guiHeight() * (1f - scale) / 2f);
                    graphics.pose().scale(scale, scale);
                    original.call(graphics, tracker);
                } finally {
                    graphics.pose().popMatrix();
                }
            }
        }
        if (view != null && view.letterbox() > 0f) {
            int height = graphics.guiHeight();
            int bar = Math.round(height * 0.16f * view.letterbox());
            int color = Math.round(255f * view.letterbox()) << 24;
            graphics.fill(0, 0, graphics.guiWidth(), bar, color);
            graphics.fill(0, height - bar, graphics.guiWidth(), height, color);
        }
        if (view != null && view.hideHud() && view.presentation() != null && view.presentation().passiveChat()) {
            this.flashback$extractRecordedPassiveChat(graphics, tracker);
        }
    }

    @WrapMethod(method = "extractCrosshair")
    private void flashback$recordedZoomCrosshair(GuiGraphicsExtractor graphics, DeltaTracker tracker, Operation<Void> original) {
        var presentation = RecordedCameraRenderState.getPresentation();
        if (presentation != null && presentation.unbound() != null && presentation.unbound().hideCrosshair()) return;
        boolean bridge = FlashbackMixinPlugin.usesSharedCrosshair() && SharedCameraCrosshair.shoulderActive();
        boolean previous = SharedCameraCrosshair.setNativeCrosshair(bridge);
        try {
            flashback$drawCrosshair(graphics, tracker, original);
        } finally {
            SharedCameraCrosshair.setNativeCrosshair(previous);
        }
    }

    @WrapOperation(method = "extractCameraOverlays", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/CameraType;isFirstPerson()Z"), require = 0)
    private boolean flashback$sharedShoulderScopeOverlay(CameraType camera, Operation<Boolean> original) {
        return original.call(camera) || FlashbackMixinPlugin.usesSharedCrosshair() && SharedCameraCrosshair.shoulderActive()
            && Minecraft.getInstance().player != null && Minecraft.getInstance().player.isScoping();
    }

    private void flashback$drawCrosshair(GuiGraphicsExtractor graphics, DeltaTracker tracker, Operation<Void> original) {
        var presentation = RecordedCameraRenderState.getPresentation();
        var zoom = presentation == null ? null : presentation.zoom();
        if (zoom == null || zoom.hudScale() == 1f || zoom.crosshairAlpha() < 1f) {
            if (zoom == null || zoom.crosshairAlpha() > 0f) original.call(graphics, tracker);
            return;
        }
        graphics.pose().pushMatrix();
        try {
            float reciprocal = 1f / zoom.hudScale();
            graphics.pose().translate(graphics.guiWidth() * (1f - reciprocal) / 2f, graphics.guiHeight() * (1f - reciprocal) / 2f);
            graphics.pose().scale(reciprocal, reciprocal);
            original.call(graphics, tracker);
        } finally {
            graphics.pose().popMatrix();
        }
    }

    @WrapOperation(method = "extractCrosshair", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIII)V"), require = 0)
    private void flashback$recordedCrosshairOpacity(GuiGraphicsExtractor graphics, RenderPipeline pipeline, Identifier sprite,
                                                   int x, int y, int width, int height, Operation<Void> original) {
        var presentation = RecordedCameraRenderState.getPresentation();
        var zoom = presentation == null ? null : presentation.zoom();
        if (zoom == null || zoom.crosshairAlpha() >= 1f) {
            original.call(graphics, pipeline, sprite, x, y, width, height);
        } else {
            graphics.blitSprite(pipeline, sprite, x, y, width, height, zoom.crosshairAlpha());
        }
    }

    @Inject(method = "canRenderCrosshairForSpectator", at = @At("HEAD"), cancellable = true)
    private void flashback$recordedSpectatorCrosshair(HitResult hit, CallbackInfoReturnable<Boolean> cir) {
        var presentation = RecordedCameraRenderState.getPresentation();
        if (presentation != null && presentation.shoulder() != null) {
            cir.setReturnValue(presentation.shoulder().has(Shoulder.VISIBLE));
        }
    }

    private static void flashback$drawZoomOverlay(GuiGraphicsExtractor graphics, Zoom zoom) {
        if (zoom.texture() == null) return;
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        if (zoom.overlay() == Zoom.VIGNETTE) {
            float fade = zoom.amount();
            graphics.blit(RenderPipelines.VIGNETTE, zoom.texture(), 0, 0, 0f, 0f, width, height, width, height,
                ARGB.colorFromFloat(1f, fade, fade, fade));
        } else if (zoom.overlay() == Zoom.SPYGLASS) {
            int size = Math.max(1, (int)(Math.min(width, height) * zoom.amount()));
            int x = (width - size) / 2;
            int y = (height - size) / 2;
            graphics.blit(RenderPipelines.GUI_TEXTURED, zoom.texture(), x, y, 0f, 0f, size, size, size, size);
            graphics.fill(0, 0, width, y, 0xff000000);
            graphics.fill(0, y + size, width, height, 0xff000000);
            graphics.fill(0, y, x, y + size, 0xff000000);
            graphics.fill(x + size, y, width, y + size, 0xff000000);
        }
    }
}
