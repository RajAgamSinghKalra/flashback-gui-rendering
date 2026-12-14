package com.moulberry.flashback.mixin.compat.waylight;

import com.moulberry.flashback.compat.ReplayWaylight;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@IfModLoaded("waylight")
@Mixin(value = LivingEntityRenderer.class, priority = 900)
public abstract class MixinWaylightAvatar {
    @Unique private static RenderStateDataKey<Boolean> flashback$waylightPlayer;
    @Unique private static boolean flashback$waylightKeyUnavailable;

    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V",
        at = @At("TAIL"))
    @SuppressWarnings("unchecked")
    private void flashback$attachLanternToRecordedPlayer(LivingEntity entity, LivingEntityRenderState state, float partial,
                                                         CallbackInfo ci) {
        if (flashback$waylightKeyUnavailable || !ReplayWaylight.active()) return;
        if (flashback$waylightPlayer == null) {
            try {
                flashback$waylightPlayer = (RenderStateDataKey<Boolean>)Class.forName("com.soradotwav.waylight.render.WaylightRenderHooks")
                    .getField("LOCAL_PLAYER_RENDER_STATE").get(null);
            } catch (ReflectiveOperationException | LinkageError error) {
                flashback$waylightKeyUnavailable = true;
                com.moulberry.flashback.Flashback.LOGGER.warn("Could not tag the recorded Waylight avatar", error);
                return;
            }
        }
        state.setData(flashback$waylightPlayer, ReplayWaylight.recordedAvatar(entity));
    }
}
