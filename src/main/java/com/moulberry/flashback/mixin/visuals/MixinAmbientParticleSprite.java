package com.moulberry.flashback.mixin.visuals;

import com.moulberry.flashback.visuals.AmbientParticleFrames;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(SingleQuadParticle.class)
public interface MixinAmbientParticleSprite extends AmbientParticleFrames.SpriteAccess {
    @Override
    @Accessor("sprite")
    TextureAtlasSprite flashback$particleSprite();
}
