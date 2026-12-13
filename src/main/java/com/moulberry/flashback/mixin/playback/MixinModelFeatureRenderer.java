package com.moulberry.flashback.mixin.playback;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.moulberry.flashback.visuals.RecordedPlayerAnimation;
import com.moulberry.flashback.compat.FoxReplayPose;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.FoxRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ModelFeatureRenderer.class)
public abstract class MixinModelFeatureRenderer {
    @WrapOperation(method = "prepareModel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/Model;setupAnim(Ljava/lang/Object;)V"))
    private void flashback$useRecordedPlayerPose(Model<Object> model, Object state, Operation<Void> original) {
        original.call(model, state);
        if ((Model<?>)model instanceof PlayerModel player && state instanceof AvatarRenderState avatar) {
            RecordedPlayerAnimation.body(player, avatar, true);
        } else if (state instanceof FoxRenderState fox) {
            FoxReplayPose.apply(model.root(), fox);
        }
    }
}
