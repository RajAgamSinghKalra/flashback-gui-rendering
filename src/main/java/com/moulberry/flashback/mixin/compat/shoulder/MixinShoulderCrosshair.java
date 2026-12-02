package com.moulberry.flashback.mixin.compat.shoulder;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.moulberry.flashback.visuals.RecordedCameraRenderState;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@IfModLoaded("shouldersurfing")
@Pseudo
@Mixin(targets = "com.github.exopandora.shouldersurfing.client.renderer.CrosshairRenderer", remap = false)
public abstract class MixinShoulderCrosshair {
    @Inject(method = "renderCustomCrosshair", at = @At("HEAD"), cancellable = true, require = 0)
    private void flashback$drawRecordedObstruction(GuiGraphicsExtractor graphics, Identifier sprite, RenderPipeline pipeline, CallbackInfo ci) {
        var presentation = RecordedCameraRenderState.getPresentation();
        if (presentation != null && presentation.shoulder() != null) {
            graphics.blitSprite(pipeline, sprite, (graphics.guiWidth() - 15) / 2, (graphics.guiHeight() - 15) / 2, 15, 15);
            ci.cancel();
        }
    }
}
