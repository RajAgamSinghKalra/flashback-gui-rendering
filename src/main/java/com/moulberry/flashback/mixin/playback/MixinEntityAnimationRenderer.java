package com.moulberry.flashback.mixin.playback;

import com.moulberry.flashback.ext.AnimationActorState;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityRenderer.class)
public class MixinEntityAnimationRenderer {
    @Inject(method = "extractRenderState", at = @At("HEAD"))
    private void flashback$identifyAnimatedEntity(Entity entity, EntityRenderState state, float partialTick, CallbackInfo ci) {
        ((AnimationActorState) state).flashback$setAnimationActor(entity.getUUID());
    }
}
