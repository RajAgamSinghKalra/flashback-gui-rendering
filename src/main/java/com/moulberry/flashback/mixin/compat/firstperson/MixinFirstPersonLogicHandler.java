package com.moulberry.flashback.mixin.compat.firstperson;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.visuals.RecordedCameraRenderState;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.minecraft.world.entity.Entity;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import com.moulberry.flashback.packet.CameraPresentation.FirstPerson;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@IfModLoaded("firstperson")
@Pseudo
@Mixin(targets = "dev.tr7zw.firstperson.LogicHandler", remap = false)
public class MixinFirstPersonLogicHandler {

    @Inject(method = "shouldApplyThirdPerson", at = @At("HEAD"), cancellable = true, remap = false)
    public void flashback$disableBodyWhenRecordedCameraPlayerWouldDisableIt(boolean thirdPerson, CallbackInfoReturnable<Boolean> cir) {
        var state = flashback$state();
        if (state != null) {
            cir.setReturnValue(!thirdPerson && state.has(FirstPerson.BODY));
            return;
        }
        if (thirdPerson || !Flashback.isInReplay()) {
            return;
        }

        Entity entity = RecordedCameraRenderState.getEffectiveCameraEntity();
        if (!(entity instanceof Player player)) {
            return;
        }

        if (player.isSleeping() || player.isAutoSpinAttack() || player.isFallFlying() || player.isScoping() ||
            (player.getSwimAmount(1.0f) != 0.0f && !player.isVisuallySwimming())) {
            cir.setReturnValue(false);
        }
    }

    @WrapOperation(method = "updatePositionOffset", at = @At(value = "INVOKE", target = "Ldev/tr7zw/firstperson/LogicHandler;isCrawlingOrSwimming(Lnet/minecraft/world/entity/player/Player;)Z", remap = false), remap = false)
    public boolean flashback$useRecordedCameraPlayerForSwimChecks(@Coerce Object instance, Player player, Operation<Boolean> original,
                                                                 @Local(argsOnly = true) Entity entity) {
        if (Flashback.isInReplay() && entity instanceof Player entityPlayer) {
            return original.call(instance, entityPlayer);
        }
        return original.call(instance, player);
    }
    private static FirstPerson flashback$state() {
        var presentation = RecordedCameraRenderState.getPresentation();
        return presentation == null ? null : presentation.firstPerson();
    }

    @Inject(method = "getOffset", at = @At("HEAD"), cancellable = true, require = 0)
    private void flashback$recordedModelOffset(CallbackInfoReturnable<Vec3> cir) {
        var state = flashback$state();
        if (state != null && state.has(FirstPerson.BODY)) cir.setReturnValue(new Vec3(state.x(), state.y(), state.z()));
    }

    @Inject(method = "showVanillaHands()Z", at = @At("HEAD"), cancellable = true, require = 0)
    private void flashback$recordedVanillaHands(CallbackInfoReturnable<Boolean> cir) {
        var state = flashback$state();
        if (state != null) cir.setReturnValue(state.has(FirstPerson.VANILLA_HANDS));
    }

    @Inject(method = "dynamicHandsEnabled()Z", at = @At("HEAD"), cancellable = true, require = 0)
    private void flashback$recordedDynamicHands(CallbackInfoReturnable<Boolean> cir) {
        var state = flashback$state();
        if (state != null) cir.setReturnValue(state.has(FirstPerson.DYNAMIC_HANDS));
    }

    @Inject(method = "hideArmsAndItems(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;)Z",
        at = @At("HEAD"), cancellable = true, require = 0)
    private void flashback$recordedArmVisibility(LivingEntity actor, ItemStack main, ItemStack offhand,
                                                CallbackInfoReturnable<Boolean> cir) {
        var state = flashback$state();
        if (state != null && (actor == RecordedCameraRenderState.getEffectiveCameraEntity() || actor == Minecraft.getInstance().player)) {
            cir.setReturnValue(state.has(FirstPerson.HIDE_ARMS));
        }
    }
}
