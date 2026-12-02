package com.moulberry.flashback.mixin.playback;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(ClientLevel.class)
public interface ClientLevelParticleInvoker {
    @Invoker("addBreakingParticles")
    void flashback$addBreakingParticles(BlockPos pos, Direction side, BlockState state);
}
