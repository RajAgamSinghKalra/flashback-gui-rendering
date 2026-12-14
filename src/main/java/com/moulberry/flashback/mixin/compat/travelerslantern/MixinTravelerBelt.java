package com.moulberry.flashback.mixin.compat.travelerslantern;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.moulberry.flashback.visuals.RecordedTravelerLantern;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@IfModLoaded("travelers_lantern")
@Pseudo
@Mixin(targets = "io.github.profetgit.travelerslantern.client.BeltClient", remap = false)
public abstract class MixinTravelerBelt {
    @Inject(method = "tick", at = @At("RETURN"), require = 0)
    private static void flashback$captureBeltSlots(Minecraft client, CallbackInfo ci) {
        RecordedTravelerLantern.capture(client);
    }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/KeyMapping;consumeClick()Z"), require = 0)
    private static boolean flashback$avoidLiveBeltActions(KeyMapping key, Operation<Boolean> original) {
        return original.call(key) && !RecordedTravelerLantern.active(Minecraft.getInstance());
    }

    @Inject(method = "beltOf", at = @At("HEAD"), cancellable = true, require = 0)
    private static void flashback$useRecordedLightItem(LivingEntity entity, CallbackInfoReturnable<ItemStack> cir) {
        var belt = RecordedTravelerLantern.belt(entity);
        if (belt != null) cir.setReturnValue(belt.worn());
    }

    @Inject(method = "lookOf", at = @At("HEAD"), cancellable = true, require = 0)
    private static void flashback$useRecordedModelItem(LivingEntity entity, CallbackInfoReturnable<ItemStack> cir) {
        var belt = RecordedTravelerLantern.belt(entity);
        if (belt != null) cir.setReturnValue(belt.visible());
    }

    @Inject(method = "unlit", at = @At("HEAD"), cancellable = true, require = 0)
    private static void flashback$useRecordedFlameState(LivingEntity entity, CallbackInfoReturnable<Boolean> cir) {
        var belt = RecordedTravelerLantern.belt(entity);
        if (belt != null) cir.setReturnValue(belt.extinguished());
    }
}
