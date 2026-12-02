package com.moulberry.flashback.mixin.compat.punchy;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.compat.CameraModCompatibility;
import com.moulberry.flashback.compat.PunchyReplayPlayer;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

import java.lang.ref.WeakReference;

@IfModLoaded("punchy")
@Mixin(FirstPersonHandsAndItemsRenderer.class)
public abstract class MixinPunchyHandSubmission {
    @Unique private WeakReference<PunchyReplayPlayer> flashback$renderPlayer = new WeakReference<>(null);

    @WrapMethod(method = "submitHandsWithItems")
    private void flashback$submitRecordedHands(float partialTick, PoseStack matrices, SubmitNodeCollector collector,
            PlayerRenderState playerState, FirstPersonHandsAndItemsRenderState hands, Operation<Void> original) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer viewer = minecraft.player;
        AbstractClientPlayer actor = Flashback.getSpectatingPlayer();
        if (viewer == null || actor == null || actor.isSpectator() || minecraft.level == null
            || playerState.avatarRenderState == null || playerState.avatarRenderState.id != actor.getId()
            || CameraModCompatibility.shouldDisableFlashbackHandSubstitution()) {
            original.call(partialTick, matrices, collector, playerState, hands);
            return;
        }

        var renderPlayer = flashback$renderPlayer.get();
        if (renderPlayer == null || renderPlayer.actor() != actor || renderPlayer.connection != viewer.connection) {
            renderPlayer = new PunchyReplayPlayer(minecraft, viewer, actor);
            flashback$renderPlayer = new WeakReference<>(renderPlayer);
        }
        renderPlayer.update();
        minecraft.player = renderPlayer;
        try {
            original.call(partialTick, matrices, collector, playerState, hands);
        } finally {
            minecraft.player = viewer;
        }
    }
}
