package com.moulberry.flashback.mixin.compat.travelerslantern;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.moulberry.flashback.visuals.RecordedTravelerLantern;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@IfModLoaded("travelers_lantern")
@Pseudo
@Mixin(targets = "io.github.profetgit.travelerslantern.client.DynamicLight", remap = false)
public abstract class MixinTravelerLight {
    @Inject(method = "update", at = @At("RETURN"), require = 0)
    private static void flashback$captureNativeBrightness(Minecraft client, CallbackInfo ci) {
        RecordedTravelerLantern.captureLight(client);
    }

    @WrapOperation(method = "update", at = @At(value = "INVOKE", target =
        "Lio/github/profetgit/travelerslantern/client/DynamicLight;levelIn(IF)F"), require = 0)
    private static float flashback$useRecordedBrightness(int base, float ambient, Operation<Float> original,
                                                          @Local Player player) {
        return RecordedTravelerLantern.light(player, 0, original.call(base, ambient));
    }

    @WrapOperation(method = "update", at = @At(value = "INVOKE", target =
        "Lio/github/profetgit/travelerslantern/client/DynamicLight;radiusIn(IF)F"), require = 0)
    private static float flashback$useRecordedRadius(int base, float ambient, Operation<Float> original,
                                                      @Local Player player) {
        return RecordedTravelerLantern.light(player, 1, original.call(base, ambient));
    }

    @WrapOperation(method = "update", at = @At(value = "NEW", target = "(DDD)Lnet/minecraft/world/phys/Vec3;"), require = 0)
    private static Vec3 flashback$restoreResolvedCenter(double x, double y, double z, Operation<Vec3> original,
                                                         @Local Player player) {
        var center = RecordedTravelerLantern.lightCenter(player);
        return center == null ? original.call(x, y, z) : center;
    }

    @WrapOperation(method = "update", at = @At(value = "INVOKE", target =
        "Lio/github/profetgit/travelerslantern/client/DynamicLight;sq(DDD)D"), require = 0)
    private static double flashback$refreshChangedRecordedSources(double dx, double dy, double dz, Operation<Double> original,
                                                                  @Local Player player) {
        // The recording already includes the native movement threshold. Apply each changed source to the landed frame.
        if ((dx != 0 || dy != 0 || dz != 0) && RecordedTravelerLantern.hasRecordedLightCenter(player)) {
            return Double.POSITIVE_INFINITY;
        }
        return original.call(dx, dy, dz);
    }
}
