package com.moulberry.flashback.mixin.compat.gnetum;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.moulberry.flashback.ui.UiOverlayCapture;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@IfModLoaded("gnetum")
@Pseudo
@Mixin(targets = "me.decce.gnetum.FramebufferBlitter", remap = false)
public abstract class MixinFramebufferBlitter {
    @Inject(method = "blit", at = @At("HEAD"))
    private static void flashback$rememberCompletedHud(RenderTarget target, GuiGraphicsExtractor graphics, CallbackInfo ci) {
        UiOverlayCapture.noteCachedHud(target);
    }
}
