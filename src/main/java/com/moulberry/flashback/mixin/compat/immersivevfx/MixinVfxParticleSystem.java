package com.moulberry.flashback.mixin.compat.immersivevfx;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.moulberry.flashback.visuals.ImmersiveVfxFrames;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.Coerce;

@IfModLoaded("immersivevfx")
@Pseudo
@Mixin(targets = "com.shinyflvres.immersivevfx.bedrock.ParticleSystem", remap = false)
public abstract class MixinVfxParticleSystem {
    @WrapMethod(method = "render", require = 0)
    private void flashback$restoreParticleDraws(@Coerce Object sink, Vec3 camera, Vec3 forward, Vec3 up, Vec3 right,
                                                Operation<Void> original) {
        ImmersiveVfxFrames.render(this, sink, camera, () -> original.call(sink, camera, forward, up, right));
    }
}
