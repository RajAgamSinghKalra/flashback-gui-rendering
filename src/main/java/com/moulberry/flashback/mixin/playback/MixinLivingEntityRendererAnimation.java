package com.moulberry.flashback.mixin.playback;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.visuals.RecordedPlayerAnimation;
import com.moulberry.flashback.visuals.RecordedPlayerAnimation.Track;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LivingEntityRenderer.class)
public abstract class MixinLivingEntityRendererAnimation {
    @WrapOperation(method = "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/LivingEntityRenderer;setupRotations(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;FF)V"))
    private void flashback$restoreBodyRotation(LivingEntityRenderer<?, ?, ?> renderer, LivingEntityRenderState state,
                                                PoseStack pose, float bodyRotation, float scale, Operation<Void> original) {
        var actor = state instanceof AvatarRenderState avatar ? RecordedPlayerAnimation.bodyActor(avatar) : null;
        if (actor == null) {
            original.call(renderer, state, pose, bodyRotation, scale);
            return;
        }
        var base = pose.last().copy();
        original.call(renderer, state, pose, bodyRotation, scale);
        if (Flashback.isInReplay()) {
            var recorded = new Matrix4f();
            if (RecordedPlayerAnimation.restore(actor, Track.BODY_ROTATION, recorded)) {
                pose.last().set(base);
                pose.mulPose(recorded);
            }
        } else {
            var relative = new Matrix4f(base.pose()).invert().mul(pose.last().pose());
            RecordedPlayerAnimation.submit(actor, Track.BODY_ROTATION, relative);
        }
    }

    @WrapOperation(method = "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/EntityModel;setupAnim(Ljava/lang/Object;)V"))
    private void flashback$alignRecordedPlayerLayers(EntityModel<?> model, Object state, Operation<Void> original) {
        original.call(model, state);
        if (model instanceof PlayerModel player && state instanceof AvatarRenderState avatar) {
            RecordedPlayerAnimation.body(player, avatar, false);
        }
    }
}
