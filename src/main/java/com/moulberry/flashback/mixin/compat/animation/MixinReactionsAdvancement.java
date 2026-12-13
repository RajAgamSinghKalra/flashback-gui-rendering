package com.moulberry.flashback.mixin.compat.animation;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.visuals.CameraStateHandler;
import com.moulberry.flashback.visuals.RecordedEntityAnimation;
import com.moulberry.flashback.visuals.RecordedEntityAnimation.Track;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@IfModLoaded("reactions")
@Pseudo
@Mixin(targets = "me.tochuuu.reactions.client.AdvancementMouthReaction", remap = false)
public class MixinReactionsAdvancement {
    @Inject(method = "active(I)Z", at = @At("RETURN"), cancellable = true, require = 0)
    private static void flashback$restoreAdvancementReaction(int id, CallbackInfoReturnable<Boolean> cir) {
        if (Flashback.RECORDER == null && !Flashback.isInReplay()) return;
        var level = Minecraft.getInstance().level;
        var actor = level == null ? null : level.getEntity(id);
        if (actor == null) return;
        if (Flashback.isInReplay()) {
            var sample = RecordedEntityAnimation.latest(actor.getUUID(), Track.REACTION_ADVANCEMENT,
                CameraStateHandler.currentReplaySampleTime(0), 1);
            if (sample != null && sample.values().length == 1) cir.setReturnValue(sample.values()[0] != 0);
        } else {
            RecordedEntityAnimation.capture(actor.getUUID(), Track.REACTION_ADVANCEMENT, "", false, cir.getReturnValue() ? 1 : 0);
        }
    }
}
