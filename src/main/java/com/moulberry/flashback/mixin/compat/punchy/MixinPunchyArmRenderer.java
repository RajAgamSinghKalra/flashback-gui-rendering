package com.moulberry.flashback.mixin.compat.punchy;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.moulberry.flashback.compat.PunchyPartTransforms;
import com.moulberry.flashback.compat.PunchyReplayPlayer;
import com.moulberry.flashback.visuals.RecordedPlayerAnimation;
import com.moulberry.flashback.visuals.RecordedPlayerAnimation.Track;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.world.entity.HumanoidArm;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

@IfModLoaded("punchy")
@Pseudo
@Mixin(targets = "punchy.client.render.PunchyArmRenderer", remap = false)
public abstract class MixinPunchyArmRenderer {
    @WrapMethod(method = "applyGeoArmToPlayer", require = 0)
    private static void flashback$sampleArm(ModelPart arm, ModelPart source, Matrix4f matrix, LocalPlayer player,
                                           HumanoidArm side, float partialTick, Operation<Void> original) {
        Track track = side == HumanoidArm.LEFT ? Track.LEFT_ARM : Track.RIGHT_ARM;
        original.call(arm, source, matrix, player, side, partialTick);
        if (arm == null || source == null) return;
        if (player instanceof PunchyReplayPlayer replayPlayer) {
            var transform = new Matrix4f();
            if (RecordedPlayerAnimation.restore(replayPlayer.actor(), track, transform, arm, source)) {
                PunchyPartTransforms.set(arm, transform);
            }
        } else {
            var transform = PunchyPartTransforms.get(arm);
            if (transform != null) RecordedPlayerAnimation.submit(player, track, transform, arm, source);
        }
    }

    @WrapMethod(method = "renderItemInHand", require = 0)
    private static void flashback$sampleHeldItem(FirstPersonHandsAndItemsRenderer renderer, PlayerModel model,
            AvatarRenderState state, LocalPlayer player, HumanoidArm side, PoseStack pose, SubmitNodeCollector collector,
            int light, Matrix4f matrix, ModelPart rig, ModelPart locator, ModelPart item, float partialTick,
            FirstPersonHandsAndItemsRenderState hands, Operation<Void> original) {
        Track track = side == HumanoidArm.LEFT ? Track.LEFT_ITEM : Track.RIGHT_ITEM;
        if (!(player instanceof PunchyReplayPlayer replayPlayer)) {
            if (matrix != null && rig != null && locator != null && item != null) {
                RecordedPlayerAnimation.submit(player, track, matrix, rig, locator, item);
            }
            original.call(renderer, model, state, player, side, pose, collector, light, matrix, rig, locator, item, partialTick, hands);
            return;
        }
        if (matrix == null || rig == null || locator == null || item == null) {
            original.call(renderer, model, state, player, side, pose, collector, light, matrix, rig, locator, item, partialTick, hands);
            return;
        }
        var rigPose = rig.storePose();
        var locatorPose = locator.storePose();
        var itemPose = item.storePose();
        var replayMatrix = new Matrix4f(matrix);
        try {
            RecordedPlayerAnimation.restore(replayPlayer.actor(), track, replayMatrix, rig, locator, item);
            original.call(renderer, model, state, player, side, pose, collector, light, replayMatrix, rig, locator, item, partialTick, hands);
        } finally {
            rig.loadPose(rigPose);
            locator.loadPose(locatorPose);
            item.loadPose(itemPose);
        }
    }
}
