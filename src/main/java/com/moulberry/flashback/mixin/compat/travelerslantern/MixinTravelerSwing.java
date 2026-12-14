package com.moulberry.flashback.mixin.compat.travelerslantern;

import com.llamalad7.mixinextras.sugar.Local;
import com.moulberry.flashback.visuals.RecordedTravelerLantern;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@IfModLoaded("travelers_lantern")
@Pseudo
@Mixin(targets = "io.github.profetgit.travelerslantern.client.Swing", remap = false)
public abstract class MixinTravelerSwing {
    @Inject(method = "orient", at = @At("HEAD"), cancellable = true, require = 0)
    private static void flashback$useRecordedBeltSwing(CallbackInfoReturnable<Quaternionf> cir,
                                                        @Local(argsOnly = true) int id) {
        var recorded = RecordedTravelerLantern.rotation(id);
        if (recorded != null) cir.setReturnValue(recorded);
    }

    @Inject(method = "orient", at = @At("RETURN"), require = 0)
    private static void flashback$captureBeltSwing(CallbackInfoReturnable<Quaternionf> cir,
                                                   @Local(argsOnly = true) int id,
                                                   @Local(argsOnly = true, ordinal = 0) boolean world) {
        if (world) RecordedTravelerLantern.captureSwing(id, cir.getReturnValue());
    }

    @Inject(method = "bobOf", at = @At("HEAD"), cancellable = true, require = 0)
    private static void flashback$useRecordedLightAnchor(int id, CallbackInfoReturnable<Vec3> cir) {
        var position = RecordedTravelerLantern.position(id, false);
        if (position != null) cir.setReturnValue(position);
    }

    @Inject(method = "wearerOf", at = @At("HEAD"), cancellable = true, require = 0)
    private static void flashback$useRecordedWearerAnchor(int id, CallbackInfoReturnable<Vec3> cir) {
        var position = RecordedTravelerLantern.position(id, true);
        if (position != null) cir.setReturnValue(position);
    }
}
