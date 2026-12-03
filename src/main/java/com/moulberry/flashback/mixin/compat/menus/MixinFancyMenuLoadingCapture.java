package com.moulberry.flashback.mixin.compat.menus;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.moulberry.flashback.Flashback;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@IfModLoaded("fancymenu")
@Pseudo
@Mixin(targets = "de.keksuccino.fancymenu.customization.global.SeamlessWorldLoadingHandler", remap = false)
public abstract class MixinFancyMenuLoadingCapture {
    @Inject(method = "captureFrameIfNeeded", at = @At("HEAD"), cancellable = true, require = 0)
    private static void flashback$keepReplayFramesOutOfWorldCache(RenderTarget target, CallbackInfo ci) {
        if (Flashback.isInReplay()) ci.cancel();
    }

    @Inject(method = "renderLoadingBackgroundIfActive", at = @At("HEAD"), cancellable = true, require = 0)
    private static void flashback$omitLiveWorldBackgroundDuringReplay(GuiGraphicsExtractor graphics, int x, int y,
                                                                     int width, int height, Screen screen,
                                                                     CallbackInfoReturnable<Boolean> cir) {
        if (Flashback.isInReplay()) cir.setReturnValue(false);
    }
}
