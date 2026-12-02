package com.moulberry.flashback.mixin.playback;

import com.moulberry.flashback.visuals.RecordedPlayerAnimation;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.conditional.IsUsingItem;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(IsUsingItem.class)
public abstract class MixinIsUsingItemModelProperty {
    @Inject(method = "get", at = @At("HEAD"), cancellable = true)
    private void flashback$useRecordedHand(ItemStack stack, ClientLevel level, LivingEntity actor, int seed,
                                           ItemDisplayContext context, CallbackInfoReturnable<Boolean> ci) {
        if (actor == null) return;
        var use = RecordedPlayerAnimation.itemUse(actor);
        if (use != null) ci.setReturnValue(use.hand() != null && actor.getItemInHand(use.hand()) == stack);
    }
}
