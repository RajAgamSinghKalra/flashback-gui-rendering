package com.moulberry.flashback.mixin.compat.iris;

import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import com.moulberry.flashback.Flashback;
import net.fabricmc.loader.api.FabricLoader;
import net.irisshaders.iris.gl.uniform.UniformHolder;
import net.irisshaders.iris.gl.uniform.UniformUpdateFrequency;
import net.irisshaders.iris.uniforms.CommonUniforms;
import net.minecraft.client.Minecraft;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@IfModLoaded("iris")
@Pseudo
@Mixin(value = CommonUniforms.class, remap = false)
public abstract class MixinIrisGrassriseUniforms {
    @Unique private static final List<Identifier> flashback$bladeSprites = List.of(
        flashback$bladeSprite("01"), flashback$bladeSprite("02"), flashback$bladeSprite("03"), flashback$bladeSprite("04"),
        flashback$bladeSprite("05"), flashback$bladeSprite("06"), flashback$bladeSprite("07"), flashback$bladeSprite("08"));
    @Unique private static boolean flashback$loggedBoundBladeAtlas;

    @Inject(method = "addNonDynamicUniforms", at = @At("TAIL"))
    private static void flashback$bindGrassriseBladeAtlas(UniformHolder uniforms, net.irisshaders.iris.shaderpack.IdMap idMap,
            net.irisshaders.iris.shaderpack.properties.PackDirectives directives,
            net.irisshaders.iris.uniforms.FrameUpdateNotifier notifier, CallbackInfo ci) {
        if (FabricLoader.getInstance().isModLoaded("grassrise_better_lighting")) {
            // Iris only registers the supplier for programs that declare this uniform.
            for (int index = 0; index < flashback$bladeSprites.size(); index++) {
                Identifier sprite = flashback$bladeSprites.get(index);
                uniforms.uniform4f(UniformUpdateFrequency.PER_FRAME, "flashbackGrassriseBladeBounds" + index,
                    () -> flashback$bladeAtlasBounds(sprite));
            }
        }
    }

    @Unique
    private static Identifier flashback$bladeSprite(String suffix) {
        return Identifier.fromNamespaceAndPath("grassrise", "block/grass_blades_" + suffix);
    }

    @Unique
    private static Vector4f flashback$bladeAtlasBounds(Identifier id) {
        var atlas = Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS);
        var sprite = atlas.getSprite(id);
        if (!id.equals(sprite.contents().name())) return new Vector4f();
        if (!flashback$loggedBoundBladeAtlas) {
            flashback$loggedBoundBladeAtlas = true;
            Flashback.LOGGER.info("Iris bound Grassrise blade atlas coordinates for the shader shadow pass");
        }
        return new Vector4f(sprite.getU0(), sprite.getV0(), sprite.getU1(), sprite.getV1());
    }
}
