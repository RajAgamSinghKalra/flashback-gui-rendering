package com.moulberry.flashback.mixin.compat.shoulder;

import com.moulberry.flashback.visuals.RecordedCameraRenderState;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@IfModLoaded("shouldersurfing")
@Pseudo
@Mixin(targets = "com.github.exopandora.shouldersurfing.client.renderer.CameraEntityRenderer", remap = false)
public abstract class MixinShoulderCameraEntityRenderer {
    @Shadow private float cameraEntityAlpha;
    @Shadow private EntityRenderState cameraEntityRenderState;

    @Inject(method = "preRenderCameraEntity", at = @At("RETURN"))
    private void flashback$restoreRecordedOpacity(Entity entity, float partialTick, CallbackInfoReturnable<Boolean> cir) {
        var presentation = RecordedCameraRenderState.getPresentation();
        if (!cir.getReturnValue() && presentation != null && presentation.shoulder() != null) {
            this.cameraEntityAlpha = presentation.shoulderOpacity();
        }
    }

    @Inject(method = "isEntityTransparentPlayer", at = @At("HEAD"), cancellable = true)
    private void flashback$chooseTranslucentBody(LivingEntityRenderState state, CallbackInfoReturnable<Boolean> cir) {
        var presentation = RecordedCameraRenderState.getPresentation();
        if (presentation != null && presentation.shoulderOpacity() < 1f && state == this.cameraEntityRenderState
            && !state.isInvisibleToPlayer) {
            cir.setReturnValue(true);
        }
    }
}
