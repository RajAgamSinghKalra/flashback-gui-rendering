package com.moulberry.flashback.mixin.compat.skyboxify;

import com.moulberry.flashback.IrisShaderCompatibility;
import com.moulberry.flashback.compat.IrisApiWrapper;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@IfModLoaded("skyboxify")
@Pseudo
@Mixin(targets = "btw.lowercase.skyboxify.skybox.renderer.SkyFeatureRenderer", remap = false)
public abstract class MixinSkyFeatureRenderer {
    @Inject(method = "endFrame", at = @At(value = "INVOKE",
        target = "Lcom/mojang/renderpearl/api/commands/RenderPass;popDebugGroup()V"))
    private void flashback$finishIrisSkyboxProgram(CallbackInfo ci) {
        if (IrisShaderCompatibility.isShaderPackInUse()) {
            // The next phase notification can precede the next program bind.
            // Release the custom sky draw's listeners so Iris attaches uniforms
            // when it binds the next program, with that program's locations.
            IrisApiWrapper.clearActiveUniformListeners();
        }
    }
}
