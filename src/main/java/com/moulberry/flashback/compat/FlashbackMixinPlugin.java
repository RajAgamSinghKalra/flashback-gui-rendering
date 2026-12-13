package com.moulberry.flashback.compat;

import com.moulberry.mixinconstraints.ConstraintsMixinPlugin;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.transformer.Config;
import java.util.List;
import java.util.Map;

/** Selects one set of crosshair hooks for the two mods that redirect the same vanilla calls. */
public final class FlashbackMixinPlugin extends ConstraintsMixinPlugin {
    private static boolean sharedCrosshair;

    @Override
    public void onLoad(String mixinPackage) {
        super.onLoad(mixinPackage);
        var loader = FabricLoader.getInstance();
        if (!loader.isModLoaded("lumevale_camera") || !loader.isModLoaded("shouldersurfing")) return;

        try {
            // Mixin selects every config before preparing any target. Its public
            // config list only exposes configs that have not yet been selected.
            var all = Config.class.getDeclaredField("allConfigs");
            all.setAccessible(true);
            var config = ((Map<?, ?>) all.get(null)).get("shouldersurfing.common.mixins.json");
            if (!(config instanceof Config handle)) return;
            var mixins = handle.getConfig().getClass().getDeclaredField("mixinClasses");
            mixins.setAccessible(true);
            Object entries = mixins.get(handle.getConfig());
            if (!(entries instanceof List<?>) || !((List<?>)entries).contains("HudMixin")) {
                mixins = handle.getConfig().getClass().getDeclaredField("mixinClassesClient");
                mixins.setAccessible(true);
                entries = mixins.get(handle.getConfig());
            }
            sharedCrosshair = entries instanceof List<?> list && list.remove("HudMixin");
            if (sharedCrosshair) LoggerFactory.getLogger("Flashback").info("Using shared Shoulder Surfing and Camera Unbound crosshair hooks");
        } catch (ReflectiveOperationException | RuntimeException error) {
            LoggerFactory.getLogger("Flashback").warn("Could not coordinate the camera mods' crosshair hooks", error);
        }
    }

    public static boolean usesSharedCrosshair() {
        return sharedCrosshair;
    }
}
