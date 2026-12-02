package com.moulberry.flashback.mixin.playback;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.moulberry.flashback.visuals.RecordedPlayerAnimation;
import net.minecraft.client.renderer.item.properties.numeric.UseDuration;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(UseDuration.class)
public abstract class MixinItemUseModelProperties {
    @WrapOperation(method = "get", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/LivingEntity;getUseItemRemainingTicks()I"))
    private int flashback$recordedRemaining(LivingEntity actor, Operation<Integer> original) {
        return flashback$useRecordedDuration(actor, original);
    }

    @WrapOperation(method = "useDuration", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/LivingEntity;getUseItemRemainingTicks()I"))
    private static int flashback$useRecordedDuration(LivingEntity actor, Operation<Integer> original) {
        var use = RecordedPlayerAnimation.itemUse(actor);
        return use == null ? original.call(actor) : use.remaining();
    }

    @WrapOperation(method = "get", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/LivingEntity;getUseItem()Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack flashback$useRecordedItem(LivingEntity actor, Operation<ItemStack> original) {
        var use = RecordedPlayerAnimation.itemUse(actor);
        return use == null ? original.call(actor) : use.hand() == null ? ItemStack.EMPTY : actor.getItemInHand(use.hand());
    }
}
