package com.moulberry.flashback.compat;

import com.moulberry.flashback.Flashback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

public final class ReplayVoxyStorage {
    public static @Nullable String captureWorldId(@Nullable Level level) {
        if (level == null || !FabricLoader.getInstance().isModLoaded("voxy")) return null;
        try {
            var type = Class.forName("me.cortex.voxy.commonImpl.WorldIdentifier");
            Object identifier = type.getMethod("of", Level.class).invoke(null, level);
            if (identifier == null) return null;
            String id = (String) type.getMethod("getWorldId").invoke(identifier);
            return isWorldId(id) ? id : null;
        } catch (ReflectiveOperationException | LinkageError ex) {
            Flashback.LOGGER.warn("Could not record Voxy world identity for relocated caches", ex);
            return null;
        }
    }

    public static boolean isWorldId(@Nullable String id) {
        return id != null && id.matches("[0-9a-f]{32}");
    }
}
