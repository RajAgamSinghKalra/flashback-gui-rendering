package com.moulberry.flashback.mixin.compat.iris;

import com.moulberry.flashback.ext.IrisPhaseUniformExt;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.irisshaders.iris.gl.program.ProgramUniforms;
import net.irisshaders.iris.gl.state.StateUpdateNotifiers;
import net.irisshaders.iris.gl.state.ValueUpdateNotifier;
import net.irisshaders.iris.gl.uniform.Uniform;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@IfModLoaded("iris")
@Mixin(value = ProgramUniforms.Builder.class, remap = false)
public abstract class MixinIrisPhaseUniformBuilder {
    @Shadow @Final private int program;

    @Inject(method = "addDynamicUniform(Lnet/irisshaders/iris/gl/uniform/Uniform;Lnet/irisshaders/iris/gl/state/ValueUpdateNotifier;)Lnet/irisshaders/iris/gl/program/ProgramUniforms$Builder;",
        at = @At("HEAD"), require = 0)
    private void flashback$trackPhaseUniformOwner(Uniform uniform, ValueUpdateNotifier notifier,
                                                  CallbackInfoReturnable<ProgramUniforms.Builder> cir) {
        if (notifier == StateUpdateNotifiers.phaseChangeNotifier && uniform instanceof IrisPhaseUniformExt owned) {
            owned.flashback$setOwningProgram(this.program);
        }
    }
}
