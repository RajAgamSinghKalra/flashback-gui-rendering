package com.moulberry.flashback.mixin.compat.terrain;

import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@IfModLoaded("voxy")
@Pseudo
@Mixin(targets = "me.cortex.voxy.common.Logger", remap = false)
public abstract class MixinVoxyHudLogging {
    @Redirect(method = "showInHUD", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/Minecraft;executeIfPossible(Ljava/lang/Runnable;)V"), require = 0)
    private static void flashback$queueHudMessage(Minecraft client, Runnable display) {
        // Sending chat inline can upload a new font glyph while terrain's render pass is open.
        client.schedule(display);
    }
}
