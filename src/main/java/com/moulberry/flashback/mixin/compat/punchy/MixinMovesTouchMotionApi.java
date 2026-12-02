package com.moulberry.flashback.mixin.compat.punchy;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.moulberry.flashback.compat.TouchMotionCapeAdapter;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

import java.util.function.Function;

@IfModLoaded("punchy_moves")
@Pseudo
@Mixin(targets = "punchymoves.client.compat.TouchMotionApi", remap = false)
public abstract class MixinMovesTouchMotionApi {
    @WrapOperation(method = "<init>(Ljava/util/function/Function;Lpunchymoves/client/compat/TouchMotionApi$NativeCalls;)V",
        at = @At(value = "INVOKE", target = "Ljava/util/function/Function;apply(Ljava/lang/Object;)Ljava/lang/Object;"), require = 0)
    private static Object flashback$resolveCapeApi(Function<?, ?> resolver, Object name, Operation<Object> original) {
        if ("strm.touchnmotion.cape.CapeFollow".equals(name)) {
            try {
                return original.call(resolver, name);
            } catch (IllegalStateException e) {
                if (!(e.getCause() instanceof ClassNotFoundException)) throw e;
                // Keep using the original API whenever the installed Touch'n Motion provides it.
                original.call(resolver, "strm.touchnmotion.cape.CapeAndElytra");
                return TouchMotionCapeAdapter.class;
            }
        }
        return original.call(resolver, name);
    }
}
