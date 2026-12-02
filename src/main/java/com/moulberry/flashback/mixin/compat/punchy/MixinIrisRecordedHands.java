package com.moulberry.flashback.mixin.compat.punchy;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.compat.CameraModCompatibility;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.level.GameType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@IfModLoaded("iris")
@Pseudo
@Mixin(targets = "net.irisshaders.iris.pathways.HandRenderer", remap = false)
public abstract class MixinIrisRecordedHands {
    @WrapOperation(method = "canRender", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;getPlayerMode()Lnet/minecraft/world/level/GameType;"), require = 0)
    private GameType flashback$useRecordedHandGameMode(MultiPlayerGameMode mode, Operation<GameType> original) {
        var actor = Flashback.getSpectatingPlayer();
        if (actor != null && FabricLoader.getInstance().isModLoaded("punchy")
            && !CameraModCompatibility.shouldDisableFlashbackHandSubstitution()) {
            return actor.gameMode() == null ? GameType.SURVIVAL : actor.gameMode();
        }
        return original.call(mode);
    }
}
