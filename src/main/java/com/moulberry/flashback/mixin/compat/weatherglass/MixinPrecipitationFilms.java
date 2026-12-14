package com.moulberry.flashback.mixin.compat.weatherglass;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.moulberry.flashback.visuals.RecordedGlassFilms;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.IntPredicate;

@IfModLoaded("weatherglass")
@Pseudo
@Mixin(targets = "com.duffopuffo.weatherglass.client.FilmSprites", remap = false)
public abstract class MixinPrecipitationFilms {
    @WrapMethod(method = "tick", require = 0)
    private static void flashback$useRecordedFilms(Minecraft client, Operation<Void> original) {
        RecordedGlassFilms.tick(client, () -> original.call(client));
    }

    @Inject(method = "uploadStrips", at = @At("HEAD"), cancellable = true, require = 0)
    private static void flashback$avoidDuplicateFilmUploads(TextureAtlas atlas, Identifier[] sprites, int size,
                                                            @Coerce Object pixels, IntPredicate changed,
                                                            boolean force, CallbackInfo ci) {
        if (RecordedGlassFilms.replaces(sprites)) ci.cancel();
    }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target =
        "Lcom/duffopuffo/weatherglass/client/FilmSprites;show(Lnet/minecraft/client/Minecraft;IZ)V"), require = 0)
    private static void flashback$useRecordedFilmVisibility(Minecraft client, int kind, boolean shown, Operation<Void> original) {
        original.call(client, kind, RecordedGlassFilms.visibility(kind, shown));
    }
}
