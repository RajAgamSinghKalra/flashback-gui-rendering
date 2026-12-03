package com.moulberry.flashback.mixin.compat.terrain;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.moulberry.flashback.compat.ReplayWorldAnimations;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundSectionBlocksUpdatePacket;
import org.spongepowered.asm.mixin.Mixin;

@IfModLoaded("fwa")
@Mixin(ClientPacketListener.class)
public abstract class MixinBlockAnimationPackets {
    @WrapMethod(method = "handleBlockUpdate")
    private void flashback$singleBlockAnimation(ClientboundBlockUpdatePacket packet, Operation<Void> original) {
        ReplayWorldAnimations.withBlockPacket(Minecraft.getInstance(), () -> original.call(packet));
    }

    @WrapMethod(method = "handleChunkBlocksUpdate")
    private void flashback$sectionBlockAnimations(ClientboundSectionBlocksUpdatePacket packet, Operation<Void> original) {
        ReplayWorldAnimations.withBlockPacket(Minecraft.getInstance(), () -> original.call(packet));
    }
}
