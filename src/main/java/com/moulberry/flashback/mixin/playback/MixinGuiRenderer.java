package com.moulberry.flashback.mixin.playback;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.moulberry.flashback.ui.UiOverlayCapture;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.function.Supplier;

@Mixin(GuiRenderer.class)
public abstract class MixinGuiRenderer {
    @Unique
    private boolean flashback$mirror;

    @WrapOperation(method = "draw", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/render/GuiRenderer;executeDrawRange(Ljava/util/function/Supplier;Lcom/mojang/blaze3d/pipeline/RenderTarget;Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;II)V"))
    private void flashback$captureUiDrawRange(GuiRenderer instance, Supplier<String> name, RenderTarget target,
                                              GpuBufferSlice transforms, int start, int end, Operation<Void> original) {
        original.call(instance, name, target, transforms, start, end);

        try {
            RenderTarget captureTarget = UiOverlayCapture.captureGuiTarget(instance);
            if (captureTarget == null) return;
            this.flashback$mirror = true;
            original.call(instance, name, captureTarget, transforms, start, end);
            UiOverlayCapture.recordMirroredDraw(name.get());
        } catch (RuntimeException exception) {
            UiOverlayCapture.abortActiveFrame("GUI mirror draw failed", exception);
        } finally {
            this.flashback$mirror = false;
        }
    }

    @WrapOperation(method = "executeDrawRange", at = @At(value = "INVOKE", target =
        "Lnet/minecraft/client/gui/render/GuiRenderer;executeDraw(Lnet/minecraft/client/gui/render/GuiRenderer$Draw;Lcom/mojang/renderpearl/api/commands/RenderPass;)V"))
    private void flashback$drawUnlessCached(GuiRenderer instance, GuiRenderer.Draw draw, RenderPass pass, Operation<Void> original) {
        if (this.flashback$mirror && UiOverlayCapture.hasMirroredCachedHud()
            && "gnetum".equals(draw.pipeline().getLocation().getNamespace())) return;
        original.call(instance, draw, pass);
    }

    @WrapOperation(method = "draw", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;processBlurEffect()V"))
    private void flashback$recordGuiBlur(GameRenderer renderer, Operation<Void> original) {
        int radius = renderer.gameRenderState().optionsRenderState.menuBackgroundBlurriness;
        original.call(renderer);
        if (radius > 0) {
            UiOverlayCapture.markGuiBlur((GuiRenderer)(Object)this, radius);
        }
    }
}
