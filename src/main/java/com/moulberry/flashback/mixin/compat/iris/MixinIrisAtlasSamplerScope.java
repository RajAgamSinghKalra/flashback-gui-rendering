package com.moulberry.flashback.mixin.compat.iris;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.moulberry.flashback.compat.AtlasSamplerScope;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.irisshaders.iris.gl.program.ProgramSamplers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

import java.util.Set;

@IfModLoaded("iris")
@Pseudo
@Mixin(value = ProgramSamplers.class, remap = false)
public abstract class MixinIrisAtlasSamplerScope {
    @WrapMethod(method = "builder", require = 0)
    private static ProgramSamplers.Builder flashback$scopeAtlasReservations(int program, Set<Integer> reserved,
                                                                            Operation<ProgramSamplers.Builder> original) {
        if (!AtlasSamplerScope.enabled()) return original.call(program, reserved);
        boolean previous = AtlasSamplerScope.enter(program);
        try {
            return original.call(program, reserved);
        } finally {
            AtlasSamplerScope.restore(previous);
        }
    }
}
