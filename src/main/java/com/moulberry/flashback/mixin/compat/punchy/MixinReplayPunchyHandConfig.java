package com.moulberry.flashback.mixin.compat.punchy;

import com.moulberry.flashback.compat.PunchyReplayPlayer;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@IfModLoaded("punchy")
@Pseudo
@Mixin(targets = "punchy.config.PunchyConfig", remap = false)
public class MixinReplayPunchyHandConfig {
    @Inject(method = "isHandBlacklisted", at = @At("HEAD"), cancellable = true, require = 0)
    private static void flashback$selectRecordedRenderer(Player player, InteractionHand hand, CallbackInfoReturnable<Boolean> cir) {
        if (!(player instanceof PunchyReplayPlayer recorded)) return;
        HumanoidArm side = hand == InteractionHand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
        if (recorded.usesRecordedPunchyHand(side)) cir.setReturnValue(false);
    }
}
