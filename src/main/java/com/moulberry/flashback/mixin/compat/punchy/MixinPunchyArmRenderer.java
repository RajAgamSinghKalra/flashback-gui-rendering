package com.moulberry.flashback.mixin.compat.punchy;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.compat.PunchyPartTransforms;
import com.moulberry.flashback.compat.PunchyReplayPlayer;
import com.moulberry.flashback.visuals.RecordedPlayerAnimation;
import com.moulberry.flashback.visuals.RecordedPlayerAnimation.Track;
import com.moulberry.flashback.visuals.RecordedEntityAnimation;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Matrix3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.Unique;

@IfModLoaded("punchy")
@Pseudo
@Mixin(targets = "punchy.client.render.PunchyArmRenderer", remap = false)
public abstract class MixinPunchyArmRenderer {
    @Unique private static final String FLASHBACK_RENDER_ITEM = "original$renderItemInHand";
    @Unique private static Matrix4f flashback$handOrigin;
    @Unique private static Matrix3f flashback$handNormal;

    @WrapMethod(method = "renderFirstPerson", require = 0)
    private static void flashback$scopeHandOrigin(FirstPersonHandsAndItemsRenderer renderer, LocalPlayer player,
            float partial, PoseStack pose, SubmitNodeCollector collector, int light,
            FirstPersonHandsAndItemsRenderState hands, Operation<Void> original) {
        if (Flashback.RECORDER == null && !(player instanceof PunchyReplayPlayer)) {
            original.call(renderer, player, partial, pose, collector, light, hands);
            return;
        }
        var oldOrigin = flashback$handOrigin;
        var oldNormal = flashback$handNormal;
        flashback$handOrigin = new Matrix4f(pose.last().pose());
        flashback$handNormal = new Matrix3f(pose.last().normal());
        try {
            original.call(renderer, player, partial, pose, collector, light, hands);
        } finally {
            flashback$handOrigin = oldOrigin;
            flashback$handNormal = oldNormal;
        }
    }

    @Inject(method = "isBlacklistedForArm", at = @At("HEAD"), cancellable = true, require = 0)
    private static void flashback$useCapturedArmRenderer(LocalPlayer player, HumanoidArm side, CallbackInfoReturnable<Boolean> cir) {
        if (player instanceof PunchyReplayPlayer recorded && recorded.usesRecordedPunchyHand(side)) {
            cir.setReturnValue(false);
        }
    }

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
        var itemStack = side == replayPlayer.getMainArm() ? hands.mainHandItem : hands.offHandItem;
        if (itemStack != null && !itemStack.isEmpty() && flashback$drawRecordedItem(replayPlayer, side, itemStack, pose, collector, light)) {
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

    @WrapOperation(method = FLASHBACK_RENDER_ITEM, at = @At(value = "INVOKE",
        target = "Lpunchy/client/animation/PunchyAnimationManager;resolveRenderStack(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/entity/HumanoidArm;Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/world/item/ItemStack;"),
        require = 0)
    private static ItemStack flashback$useRecordedHeldStack(Player player, HumanoidArm side, ItemStack held,
                                                            Operation<ItemStack> original,
                                                            @Local(argsOnly = true) FirstPersonHandsAndItemsRenderState hands) {
        ItemStack resolved = original.call(player, side, held);
        if (resolved.isEmpty() && player instanceof PunchyReplayPlayer recorded && recorded.usesRecordedPunchyHand(side)) {
            ItemStack visible = side == player.getMainArm() ? hands.mainHandItem : hands.offHandItem;
            if (visible != null && !visible.isEmpty()) return visible;
        }
        return resolved;
    }

    @WrapMethod(method = "submitVanillaItem", require = 0)
    private static ItemDisplayContext flashback$recordFinalItemPose(LocalPlayer player, ItemStack stack,
            ItemDisplayContext display, PoseStack pose, SubmitNodeCollector collector, int light,
            Operation<ItemDisplayContext> original) {
        if (Flashback.RECORDER == null || flashback$handOrigin == null || stack.isEmpty()) {
            return original.call(player, stack, display, pose, collector, light);
        }
        float[] values = new float[26];
        new Matrix4f(flashback$handOrigin).invert().mul(pose.last().pose()).get(values);
        new Matrix3f(flashback$handNormal).invert().mul(pose.last().normal()).get(values, 16);
        var usedDisplay = original.call(player, stack, display, pose, collector, light);
        values[25] = usedDisplay.ordinal();
        RecordedEntityAnimation.capture(player.getUUID(), flashback$itemTrack(usedDisplay.leftHand()),
            BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(), false, values);
        return usedDisplay;
    }

    @Unique
    private static boolean flashback$drawRecordedItem(PunchyReplayPlayer player, HumanoidArm side, ItemStack stack,
            PoseStack pose, SubmitNodeCollector collector, int light) {
        if (flashback$handOrigin == null) return false;
        float[] values = RecordedEntityAnimation.pose(player.actor().getUUID(), flashback$itemTrack(side == HumanoidArm.LEFT),
            BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(), 26);
        if (values == null) return false;
        var contexts = ItemDisplayContext.values();
        int context = (int)values[25];
        if (context < 0 || context >= contexts.length) return false;
        var state = new ItemStackRenderState();
        Minecraft.getInstance().getItemModelResolver().updateForLiving(state, stack, contexts[context], player.actor());
        pose.pushPose();
        try {
            pose.last().pose().set(flashback$handOrigin).mul(new Matrix4f().set(values));
            pose.last().normal().set(flashback$handNormal).mul(new Matrix3f().set(values, 16));
            state.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
        } finally {
            pose.popPose();
        }
        return true;
    }

    @Unique
    private static RecordedEntityAnimation.Track flashback$itemTrack(boolean left) {
        return left ? RecordedEntityAnimation.Track.PUNCHY_LEFT_ITEM_DRAW : RecordedEntityAnimation.Track.PUNCHY_RIGHT_ITEM_DRAW;
    }
}
