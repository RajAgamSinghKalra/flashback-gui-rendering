package com.moulberry.flashback.mixin.playback;

import com.moulberry.flashback.ext.AnimationActorState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

import java.util.UUID;

@Mixin(EntityRenderState.class)
public class MixinEntityAnimationRenderState implements AnimationActorState {
    @Unique private UUID flashback$animationActor;

    @Override
    public UUID flashback$getAnimationActor() {
        return this.flashback$animationActor;
    }

    @Override
    public void flashback$setAnimationActor(UUID actor) {
        this.flashback$animationActor = actor;
    }
}
