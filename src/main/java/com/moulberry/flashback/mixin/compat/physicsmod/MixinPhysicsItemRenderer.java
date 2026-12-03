package com.moulberry.flashback.mixin.compat.physicsmod;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.moulberry.flashback.compat.ReplayPhysics;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;

@IfModLoaded("physicsmod")
@Mixin(ItemEntityRenderer.class)
public abstract class MixinPhysicsItemRenderer {
    @WrapMethod(method = "extractRenderState(Lnet/minecraft/world/entity/item/ItemEntity;Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;F)V")
    private void flashback$restoreRecordedItemRotation(ItemEntity item, ItemEntityRenderState state, float partialTick, Operation<Void> original) {
        float rotation = ((ReplayPhysics.ItemRotation) item).flashback$getPhysicsRotation(partialTick);
        if (!Float.isFinite(rotation)) {
            original.call(item, state, partialTick);
            return;
        }

        float previous = item.flyDist;
        try {
            original.call(item, state, partialTick);
            ReplayPhysics.setItemRenderRotation(state, rotation);
        } finally {
            item.flyDist = previous;
        }
    }
}
