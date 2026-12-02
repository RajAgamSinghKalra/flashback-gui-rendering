package com.moulberry.flashback.mixin.compat.spatial;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.moulberry.flashback.ui.UiOverlayCapture;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.minecraft.client.renderer.StagedVertexBuffer;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@IfModLoaded("spatial_gui")
@Pseudo
@Mixin(targets = "org.tastytrash.spatialGUI.render.WorldScreenRenderer", remap = false)
public abstract class MixinWorldScreenRenderer {
    @Unique
    private @Nullable RenderTarget flashback$captureTarget;

    @WrapMethod(method = "drawScreenMesh")
    private void flashback$captureProjectedScreen(StagedVertexBuffer.ExecuteInfo mesh, GpuTextureView texture,
                                                 Operation<Void> original) {
        original.call(mesh, texture);
        var target = UiOverlayCapture.captureSpatialTarget();
        if (target == null) return;
        this.flashback$captureTarget = target;
        try {
            original.call(mesh, texture);
        } catch (RuntimeException exception) {
            UiOverlayCapture.abortActiveFrame("Spatial GUI screen capture failed", exception);
        } finally {
            this.flashback$captureTarget = null;
        }
    }

    @WrapMethod(method = "drawOverlay")
    private void flashback$captureProjectedOverlay(StagedVertexBuffer.ExecuteInfo mesh, Operation<Void> original) {
        original.call(mesh);
        var target = UiOverlayCapture.captureSpatialTarget();
        if (target == null) return;
        this.flashback$captureTarget = target;
        try {
            original.call(mesh);
        } catch (RuntimeException exception) {
            UiOverlayCapture.abortActiveFrame("Spatial GUI overlay capture failed", exception);
        } finally {
            this.flashback$captureTarget = null;
        }
    }

    @ModifyExpressionValue(method = {"drawScreenMesh", "drawOverlay"}, at = @At(value = "INVOKE",
        target = "Lcom/mojang/blaze3d/pipeline/RenderTarget;getColorTextureView()Lcom/mojang/renderpearl/api/textures/GpuTextureView;"))
    private GpuTextureView flashback$mirrorProjectedUi(GpuTextureView liveOutput) {
        var target = this.flashback$captureTarget;
        return target == null ? liveOutput : target.getColorTextureView();
    }
}
