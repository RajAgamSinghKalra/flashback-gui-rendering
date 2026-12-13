package com.moulberry.flashback.mixin.compat.animation;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.visuals.CameraStateHandler;
import com.moulberry.flashback.visuals.RecordedEntityAnimation;
import com.moulberry.flashback.visuals.RecordedEntityAnimation.Track;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.lang.reflect.Constructor;
import java.lang.reflect.RecordComponent;
import java.util.Arrays;

@IfModLoaded("reactions")
@Pseudo
@Mixin(targets = "me.tochuuu.reactions.client.PlayerActionAnimationState", remap = false)
public class MixinReactionsActionState {
    @Unique private static Constructor<?> flashback$snapshot;
    @Unique private static RecordComponent[] flashback$components;
    @Unique private static boolean flashback$unavailable;

    @Inject(method = "snapshot", at = @At("RETURN"), cancellable = true, require = 0)
    private static void flashback$restoreActionReactions(int entityId, CallbackInfoReturnable<Object> cir) {
        if (flashback$unavailable || Flashback.RECORDER == null && !Flashback.isInReplay()) return;
        var level = Minecraft.getInstance().level;
        var entity = level == null ? null : level.getEntity(entityId);
        var nativeState = cir.getReturnValue();
        if (entity == null || nativeState == null) return;
        try {
            if (flashback$snapshot == null) {
                var type = nativeState.getClass();
                flashback$components = type.getRecordComponents();
                flashback$snapshot = type.getConstructor(
                    Arrays.stream(flashback$components).map(RecordComponent::getType).toArray(Class<?>[]::new));
            }
            var components = flashback$components;
            if (Flashback.isInReplay()) {
                var sample = RecordedEntityAnimation.latest(entity.getUUID(), Track.REACTION_ACTION,
                    CameraStateHandler.currentReplaySampleTime(0), 1);
                if (sample == null || sample.values().length != components.length) return;
                Object[] values = new Object[components.length];
                for (int i = 0; i < values.length; i++) {
                    var type = components[i].getType();
                    float value = sample.values()[i];
                    if (type == boolean.class) values[i] = value != 0;
                    else if (type == float.class) values[i] = value;
                    else {
                        var constants = type.getEnumConstants();
                        if (constants == null || value < 0 || value >= constants.length) return;
                        values[i] = constants[(int)value];
                    }
                }
                cir.setReturnValue(flashback$snapshot.newInstance(values));
            } else {
                float[] values = new float[components.length];
                for (int i = 0; i < values.length; i++) {
                    Object value = components[i].getAccessor().invoke(nativeState);
                    if (value instanceof Enum<?> variant) values[i] = variant.ordinal();
                    else if (value instanceof Boolean flag) values[i] = flag ? 1 : 0;
                    else if (value instanceof Float number) values[i] = number;
                    else return;
                }
                RecordedEntityAnimation.capture(entity.getUUID(), Track.REACTION_ACTION, "", false, values);
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            flashback$unavailable = true;
            Flashback.LOGGER.warn("Reactions action state unavailable", error);
        }
    }
}
