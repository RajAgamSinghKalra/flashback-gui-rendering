package com.moulberry.flashback.mixin.compat.inventorysorter;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.net.URL;
import java.util.Set;

@IfModLoaded("inventorysorter")
@Pseudo
@Mixin(targets = "net.kyrptonaught.inventorysorter.compat.sources.OfficialListLoader", remap = false)
public abstract class MixinOfficialListLoader {
    @WrapOperation(method = "downloadIndividualList", at = @At(value = "INVOKE",
        target = "Ljava/net/URL;openStream()Ljava/io/InputStream;"), require = 0)
    private InputStream flashback$boundCompatibilityDownload(URL url, Operation<InputStream> original) throws IOException {
        var connection = url.openConnection();
        connection.setConnectTimeout(5000);
        connection.setReadTimeout(5000);
        return connection.getInputStream();
    }

    @WrapOperation(method = "downloadIndividualList", at = @At(value = "INVOKE",
        target = "Lnet/kyrptonaught/inventorysorter/compat/Compatibility;parseJson(Ljava/io/Reader;)Ljava/util/Set;"), require = 0)
    private Set<Identifier> flashback$closeCompatibilityStream(Reader reader, Operation<Set<Identifier>> original) throws IOException {
        try (reader) {
            return original.call(reader);
        }
    }
}
