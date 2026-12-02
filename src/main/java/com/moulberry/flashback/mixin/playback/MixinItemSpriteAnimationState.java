package com.moulberry.flashback.mixin.playback;

import com.moulberry.flashback.ext.ReplaySpriteAnimation;
import net.minecraft.client.renderer.texture.SpriteContents;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(SpriteContents.AnimationState.class)
public abstract class MixinItemSpriteAnimationState implements ReplaySpriteAnimation {
    @Shadow @Final private SpriteContents.AnimatedTexture animationInfo;
    @Shadow private int frame;
    @Shadow private int subFrame;
    @Shadow private boolean isDirty;
    @Unique private long flashback$duration;

    @Override
    public void flashback$seek(long tick) {
        var frames = animationInfo.frames;
        if (frames.isEmpty()) return;
        if (flashback$duration <= 0) {
            for (var entry : frames) flashback$duration += entry.time();
        }
        if (flashback$duration <= 0) return;
        long remaining = Math.floorMod(tick, flashback$duration);
        int next = 0;
        while (remaining >= frames.get(next).time()) remaining -= frames.get(next++).time();
        // A noninterpolated sprite only needs a GPU upload when its visible frame changes.
        isDirty = frame != next;
        frame = next;
        subFrame = (int) remaining;
    }
}
