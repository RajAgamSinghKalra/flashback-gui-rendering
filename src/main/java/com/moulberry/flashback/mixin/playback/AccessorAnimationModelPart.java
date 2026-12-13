package com.moulberry.flashback.mixin.playback;

import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;

@Mixin(ModelPart.class)
public interface AccessorAnimationModelPart {
    @Accessor("children")
    Map<String, ModelPart> flashback$animationChildren();
}
