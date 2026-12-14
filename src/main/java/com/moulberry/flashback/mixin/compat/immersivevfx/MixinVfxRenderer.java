package com.moulberry.flashback.mixin.compat.immersivevfx;

import com.moulberry.flashback.visuals.ImmersiveVfxFrames;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@IfModLoaded("immersivevfx")
@Pseudo
@Mixin(targets = "com.shinyflvres.immersivevfx.client.VfxRenderer", remap = false)
public abstract class MixinVfxRenderer {
    @Inject(method = "quad", at = @At("HEAD"), require = 0)
    private void flashback$recordQuad(@Coerce Object definition, double x0, double y0, double z0, double x1, double y1,
                                      double z1, double x2, double y2, double z2, double x3, double y3, double z3,
                                      float u0, float u1, float v0, float v1, float a, float r, float g, float b,
                                      int light, boolean weather, boolean floating, CallbackInfo ci) {
        ImmersiveVfxFrames.quad(definition, x0, y0, z0, x1, y1, z1, x2, y2, z2, x3, y3, z3,
            u0, u1, v0, v1, a, r, g, b, light, weather, floating);
    }
}
