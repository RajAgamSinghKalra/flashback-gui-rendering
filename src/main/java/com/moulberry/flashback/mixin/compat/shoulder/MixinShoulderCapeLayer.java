package com.moulberry.flashback.mixin.compat.shoulder;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.moulberry.flashback.compat.ShoulderCameraOpacity;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.CapeLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@IfModLoaded("shouldersurfing")
@Mixin(CapeLayer.class)
public abstract class MixinShoulderCapeLayer {
    @WrapOperation(method = "submit*", at = @At(value = "INVOKE", target =
        "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitModel(Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/rendertype/RenderType;III)V"))
    private <S> void flashback$blendShoulderCape(SubmitNodeCollector collector, Model<? super S> model, S state,
                                                PoseStack pose, RenderType type, int light, int overlay, int outline,
                                                Operation<Void> original) {
        if (state instanceof AvatarRenderState avatar && avatar.skin.cape() != null
            && ShoulderCameraOpacity.needsTranslucentCape(avatar)) {
            type = RenderTypes.entityTranslucent(avatar.skin.cape().texturePath());
        }
        original.call(collector, model, state, pose, type, light, overlay, outline);
    }
}
