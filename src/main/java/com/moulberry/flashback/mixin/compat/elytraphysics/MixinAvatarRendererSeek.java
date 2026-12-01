package com.moulberry.flashback.mixin.compat.elytraphysics;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.compat.ElytraCloakReset;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.minecraft.client.entity.ClientAvatarEntity;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;
import java.util.WeakHashMap;

/** Discard future cloak inertia when a replay seeks. */
@IfModLoaded("elytra_physics")
@Mixin(AvatarRenderer.class)
public abstract class MixinAvatarRendererSeek {
    @Unique private static final Map<Avatar, Integer> flashback$lastSeeks = new WeakHashMap<>();

    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V", at = @At("HEAD"), require = 0)
    private void flashback$resetCloakOnSeek(Avatar avatar, AvatarRenderState state, float partialTick, CallbackInfo ci) {
        if (!Flashback.isInReplay() || !(avatar instanceof ClientAvatarEntity client)) return;
        var server = Flashback.getReplayServer();
        if (server == null) return;
        int seek = server.getSeekGeneration();
        Integer previous = flashback$lastSeeks.put(avatar, seek);
        if (previous != null && previous != seek && client.avatarState() instanceof ElytraCloakReset cloak) {
            cloak.flashback$resetCloak(avatar.position());
        }
    }
}
