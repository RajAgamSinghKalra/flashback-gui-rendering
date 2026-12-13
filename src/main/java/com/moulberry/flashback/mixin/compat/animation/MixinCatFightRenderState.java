package com.moulberry.flashback.mixin.compat.animation;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.visuals.RecordedEntityAnimation;
import com.moulberry.flashback.visuals.RecordedEntityAnimation.Track;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.minecraft.client.renderer.entity.CatRenderer;
import net.minecraft.client.renderer.entity.state.CatRenderState;
import net.minecraft.world.entity.animal.feline.Cat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Method;

@IfModLoaded("catfighting")
@Mixin(value = CatRenderer.class, priority = 900)
public class MixinCatFightRenderState {
    @Unique private static Method[] flashback$catPoseAccess;
    @Unique private static boolean flashback$catPoseUnavailable;

    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/animal/feline/Cat;Lnet/minecraft/client/renderer/entity/state/CatRenderState;F)V",
        at = @At("RETURN"), order = 1500)
    private void flashback$catPose(Cat cat, CatRenderState state, float partialTick, CallbackInfo ci) {
        if (flashback$catPoseUnavailable || Flashback.RECORDER == null && !Flashback.isInReplay()) return;
        try {
            if (flashback$catPoseAccess == null) {
                var type = Class.forName("chesy.catfighting.client.CatRenderStateAccess");
                flashback$catPoseAccess = new Method[] {
                    type.getMethod("catfighting$getArch"), type.getMethod("catfighting$getFight"), type.getMethod("catfighting$getSquash"),
                    type.getMethod("catfighting$setArch", float.class), type.getMethod("catfighting$setFight", float.class),
                    type.getMethod("catfighting$setSquash", float.class)
                };
            }
            var access = flashback$catPoseAccess;
            var actor = cat.getUUID();
            if (Flashback.isInReplay()) {
                float[] values = RecordedEntityAnimation.pose(actor, Track.CAT_FIGHT, "", 4);
                if (values == null) return;
                for (int i = 0; i < 3; i++) access[i + 3].invoke(state, values[i]);
                state.ageInTicks = values[3];
            } else {
                RecordedEntityAnimation.capture(actor, Track.CAT_FIGHT, "", false,
                    (float)access[0].invoke(state), (float)access[1].invoke(state),
                    (float)access[2].invoke(state), state.ageInTicks);
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            flashback$catPoseUnavailable = true;
            Flashback.LOGGER.warn("Cat Fighting render-state access unavailable", error);
        }
    }
}
