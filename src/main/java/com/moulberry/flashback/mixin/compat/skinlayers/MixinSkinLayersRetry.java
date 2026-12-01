package com.moulberry.flashback.mixin.compat.skinlayers;

import com.moulberry.flashback.Flashback;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Avatar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;
import java.util.WeakHashMap;

/** Retry failed asynchronous skin lookups instead of caching a flat layer forever. */
@IfModLoaded("skinlayers3d")
@Pseudo
@Mixin(targets = "dev.tr7zw.skinlayers.SkinUtil", remap = false)
public abstract class MixinSkinLayersRetry {
    @Unique private static final Map<Object, Long> flashback$lastRetry = new WeakHashMap<>();
    @Unique private static boolean flashback$warned;

    @Inject(method = "setup3dLayers(Lnet/minecraft/world/entity/Avatar;Ldev/tr7zw/skinlayers/accessor/PlayerSettings;Z)Z", at = @At("HEAD"), require = 0, remap = false)
    private static void flashback$retryPendingSkin(Avatar avatar, @Coerce Object settings, boolean slim, CallbackInfoReturnable<Boolean> cir) {
        if (!Flashback.isInReplay()) return;
        try {
            Class<?> api = Class.forName("dev.tr7zw.skinlayers.accessor.PlayerSettings");
            Object current = api.getMethod("getCurrentSkin").invoke(settings);
            Object mesh = api.getMethod("getHeadMesh").invoke(settings);
            if (current == null || mesh != null) return;
            long now = System.nanoTime();
            Long previous = flashback$lastRetry.get(settings);
            if (previous != null && now - previous < 1_000_000_000L) return;
            flashback$lastRetry.put(settings, now);
            api.getMethod("setCurrentSkin", Identifier.class).invoke(settings, new Object[]{null});
        } catch (ReflectiveOperationException | LinkageError e) {
            if (!flashback$warned) {
                flashback$warned = true;
                Flashback.LOGGER.warn("3D Skin Layers replay retry unavailable", e);
            }
        }
    }
}
