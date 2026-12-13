package com.moulberry.flashback.mixin.compat.punchy;

import com.moulberry.flashback.compat.PunchyReplayPlayer;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@IfModLoaded("punchy")
@Pseudo
@Mixin(targets = "punchy.client.state.HandEquipStateMachine", remap = false)
public class MixinReplayHandEquip {
    @Inject(method = "shouldAllowVanillaHandOut", at = @At("HEAD"), cancellable = true, require = 0)
    private static void flashback$useRecordedHandOut(InteractionHand hand, CallbackInfoReturnable<Boolean> cir) {
        if (!(Minecraft.getInstance().player instanceof PunchyReplayPlayer viewer)) return;
        HumanoidArm side = hand == InteractionHand.MAIN_HAND ? viewer.getMainArm() : viewer.getMainArm().getOpposite();
        if (viewer.usesRecordedPunchyHand(side)) cir.setReturnValue(false);
    }
}
