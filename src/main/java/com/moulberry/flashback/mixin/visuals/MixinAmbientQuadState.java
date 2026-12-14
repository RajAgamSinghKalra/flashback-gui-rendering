package com.moulberry.flashback.mixin.visuals;

import com.moulberry.flashback.visuals.AmbientParticleFrames;
import net.minecraft.client.particle.SingleQuadParticle.Layer;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(QuadParticleRenderState.class)
public class MixinAmbientQuadState {
    @Inject(method = "add", at = @At("HEAD"), cancellable = true)
    private void flashback$recordAmbientQuad(Layer layer, float x, float y, float z, float qx, float qy, float qz,
                                             float qw, float size, float u0, float u1, float v0, float v1,
                                             int color, int light, CallbackInfo ci) {
        if (AmbientParticleFrames.quad(layer,x,y,z,qx,qy,qz,qw,size,u0,u1,v0,v1,color,light)) ci.cancel();
    }
}
