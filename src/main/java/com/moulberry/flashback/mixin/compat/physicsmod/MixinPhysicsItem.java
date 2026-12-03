package com.moulberry.flashback.mixin.compat.physicsmod;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.compat.ReplayPhysics;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@IfModLoaded("physicsmod")
@Mixin(ItemEntity.class)
public abstract class MixinPhysicsItem implements ReplayPhysics.ItemRotation {
    @Unique private float flashback$previousRotation = Float.NaN;
    @Unique private float flashback$rotation = Float.NaN;
    @Unique private int flashback$rotationGeneration;

    @Override
    public void flashback$setPhysicsRotation(float rotation) {
        var replay = Flashback.getReplayServer();
        if (replay == null || !Float.isFinite(rotation)) return;
        int generation = replay.getSeekGeneration();
        this.flashback$previousRotation = this.flashback$rotationGeneration == generation && Float.isFinite(this.flashback$rotation)
            && rotation != 0f ? this.flashback$rotation : rotation;
        this.flashback$rotation = rotation;
        this.flashback$rotationGeneration = generation;
    }

    @Override
    public float flashback$getPhysicsRotation(float partialTick) {
        var replay = Flashback.getReplayServer();
        if (replay == null || this.flashback$rotationGeneration != replay.getSeekGeneration()) return Float.NaN;
        return Mth.lerp(partialTick, this.flashback$previousRotation, this.flashback$rotation);
    }
}
