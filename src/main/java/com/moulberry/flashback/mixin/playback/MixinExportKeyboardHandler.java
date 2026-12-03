package com.moulberry.flashback.mixin.playback;

import com.mojang.blaze3d.platform.InputConstants;
import com.moulberry.flashback.Flashback;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = KeyboardHandler.class, priority = 1100)
public abstract class MixinExportKeyboardHandler {
    @Unique private boolean flashback$exportOwnsEscape;

    @Inject(method = "keyPress", at = @At("HEAD"), cancellable = true)
    private void flashback$consumeExportEscape(long window, int action, KeyEvent key, CallbackInfo ci) {
        if (key.key() != InputConstants.KEY_ESCAPE || !this.flashback$exportOwnsEscape && !Flashback.isExporting()) return;
        this.flashback$exportOwnsEscape = action != InputConstants.RELEASE;
        if (Flashback.isExporting()) Flashback.EXPORT_JOB.setEscapeKeyPressed(this.flashback$exportOwnsEscape);
        ci.cancel();
    }
}
