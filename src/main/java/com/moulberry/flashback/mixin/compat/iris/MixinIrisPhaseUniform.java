package com.moulberry.flashback.mixin.compat.iris;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.moulberry.flashback.ext.IrisPhaseUniformExt;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL41C;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@IfModLoaded("iris")
@Pseudo
@Mixin(targets = "net.irisshaders.iris.gl.uniform.IntUniform", remap = false)
public abstract class MixinIrisPhaseUniform implements IrisPhaseUniformExt {
    @Unique private int flashback$owningProgram;

    @Override
    public void flashback$setOwningProgram(int program) {
        this.flashback$owningProgram = program;
    }

    @WrapOperation(method = "updateValue", at = @At(value = "INVOKE",
        target = "Lcom/mojang/renderpearl/backend/opengl/GlStateManager;_glUniform1i(II)V"), require = 0)
    private void flashback$updatePhaseOnItsProgram(int location, int value, Operation<Void> original) {
        // A phase listener can run after another renderer has bound its own
        // program. The numeric uniform location belongs to the Iris program.
        if (this.flashback$owningProgram != 0 && GL.getCapabilities().glProgramUniform1i != 0L) {
            GL41C.glProgramUniform1i(this.flashback$owningProgram, location, value);
        } else {
            original.call(location, value);
        }
    }
}
