package com.moulberry.flashback.mixin.compat.terrain;

import com.moulberry.flashback.Flashback;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;

@IfModLoaded("voxy")
@Pseudo
@Mixin(targets = "me.cortex.voxy.client.compat.FlashbackCompat", remap = false)
public abstract class MixinVoxyReplayStorage {
    @Inject(method = "getReplayStoragePath", at = @At("RETURN"), cancellable = true)
    private static void flashback$relocateLocalWorldCache(CallbackInfoReturnable<Path> cir) {
        if (cir.getReturnValue() != null) return;
        var replay = Flashback.getReplayServer();
        if (replay == null) return;
        var metadata = replay.getMetadata();
        if (metadata.voxyWorldId == null) return;
        var storedPath = metadata.toJson().get("voxy_storage_path");
        if (storedPath == null || !storedPath.isJsonPrimitive() || !storedPath.getAsJsonPrimitive().isString()) return;

        // A moved local world can still supply its LODs. Only match the exact
        // save folder in this profile and leave the original record untouched.
        try {
            Path recorded = Path.of(storedPath.getAsString());
            if (recorded.getNameCount() < 3 || !recorded.endsWith("voxy")) return;
            int names = recorded.getNameCount();
            if (!recorded.getName(names - 3).toString().equals("saves")) return;
            Path saves = Minecraft.getInstance().gameDirectory.toPath().resolve("saves").toRealPath();
            Path moved = saves.resolve(recorded.getName(names - 2).toString()).resolve("voxy");
            if (!Files.isRegularFile(moved.resolve("config.json"))
                    || !Files.isDirectory(moved.resolve(metadata.voxyWorldId).resolve("storage"))) return;
            Path real = moved.toRealPath();
            Path storage = real.resolve(metadata.voxyWorldId).resolve("storage").toRealPath();
            if (real.startsWith(saves) && storage.startsWith(real)) {
                cir.setReturnValue(real);
                Flashback.LOGGER.info("Reusing Voxy cache from a relocated local replay world");
            }
        } catch (IOException | InvalidPathException ignored) {
            // A replay without a usable cache falls back to Voxy's own ingestion.
        }
    }
}
