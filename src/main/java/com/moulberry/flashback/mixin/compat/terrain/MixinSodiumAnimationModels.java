package com.moulberry.flashback.mixin.compat.terrain;

import com.moulberry.flashback.compat.ReplayWorldAnimations;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@IfModLoaded("fwa")
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.chunk.compile.pipeline.BlockRenderer", remap = false)
public abstract class MixinSodiumAnimationModels {
    @ModifyVariable(method = "renderModel", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
    private BlockStateModel flashback$animatedModel(BlockStateModel model, BlockStateModel original,
                                                     BlockState state, BlockPos pos, BlockPos origin) {
        return ReplayWorldAnimations.replaceAnimatedMesh(model, state, pos);
    }
}
