package com.moulberry.flashback.mixin.compat.inventorysorter;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@IfModLoaded("inventorysorter")
@Pseudo
@Mixin(targets = "net.kyrptonaught.inventorysorter.compat.Compatibility", remap = false)
public abstract class MixinCompatibilityLoader {
    @WrapOperation(method = "load", at = @At(value = "INVOKE", target = "Ljava/lang/Thread;start()V"), require = 0)
    private void flashback$allowExitDuringCompatibilityRefresh(Thread loader, Operation<Void> start) {
        // These background workers refresh in-memory compatibility lists.
        // A delayed fetch must not keep the JVM alive after Minecraft closes.
        loader.setDaemon(true);
        start.call(loader);
    }
}
