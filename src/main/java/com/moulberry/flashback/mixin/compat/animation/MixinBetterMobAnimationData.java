package com.moulberry.flashback.mixin.compat.animation;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.ext.AnimationActorState;
import com.moulberry.flashback.visuals.RecordedEntityAnimation;
import com.moulberry.flashback.visuals.RecordedEntityAnimation.Track;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

@IfModLoaded("betteranimationscollection")
@Pseudo
@Mixin(targets = "fuzs.puzzleslib.common.api.client.renderer.v2.RenderStateExtraData", remap = false)
public class MixinBetterMobAnimationData {
    @WrapMethod(method = "set", require = 0)
    private static void flashback$recordMobAnimationData(Object state, ContextKey<?> property, Object value,
                                                           Operation<Void> original) {
        if (!(state instanceof AnimationActorState render) || render.flashback$getAnimationActor() == null
            || !property.name().getNamespace().equals("betteranimationscollection")
            || Flashback.RECORDER == null && !Flashback.isInReplay()) {
            original.call(state, property, value);
            return;
        }
        Track track = switch (property.name().getPath()) {
            case "ambient_sound_time" -> Track.AMBIENT_SOUND;
            case "walk_animation_pos" -> Track.SLIME_WALK;
            case "target_squish" -> Track.SLIME_SQUISH;
            case "delta_movement" -> Track.SQUID_MOVEMENT;
            default -> null;
        };
        if (track != null) {
            var actor = render.flashback$getAnimationActor();
            if (value instanceof Float number) {
                if (Flashback.isInReplay()) {
                    float[] saved = RecordedEntityAnimation.pose(actor, track, "", 1);
                    if (saved != null) value = saved[0];
                } else RecordedEntityAnimation.capture(actor, track, "", false, number);
            } else if (value instanceof Vec3 motion) {
                if (Flashback.isInReplay()) {
                    float[] saved = RecordedEntityAnimation.pose(actor, track, "", 3);
                    if (saved != null) value = new Vec3(saved[0], saved[1], saved[2]);
                } else RecordedEntityAnimation.capture(actor, track, "", false, (float)motion.x, (float)motion.y, (float)motion.z);
            }
        }
        original.call(state, property, value);
    }
}
