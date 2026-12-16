package com.moulberry.flashback.mixin.compat.animation;

import com.moulberry.flashback.compat.PlayfulCatsReplay;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.minecraft.client.renderer.entity.CatRenderer;
import net.minecraft.client.renderer.entity.state.CatRenderState;
import net.minecraft.world.entity.animal.feline.Cat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@IfModLoaded("playfulcats")
@Mixin(value = CatRenderer.class, priority = 890)
abstract class MixinPlayfulCatsRenderState {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/animal/feline/Cat;Lnet/minecraft/client/renderer/entity/state/CatRenderState;F)V",
        at = @At("RETURN"), order = 1600)
    private void flashback$apply(Cat cat, CatRenderState state, float partialTick, CallbackInfo ci) {
        PlayfulCatsReplay.apply(cat, state);
    }
}
