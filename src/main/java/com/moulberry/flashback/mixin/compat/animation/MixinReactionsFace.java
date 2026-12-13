package com.moulberry.flashback.mixin.compat.animation;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.ext.AnimationActorState;
import com.moulberry.flashback.visuals.CameraStateHandler;
import com.moulberry.flashback.visuals.RecordedEntityAnimation;
import com.moulberry.flashback.visuals.RecordedEntityAnimation.Track;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

import java.util.UUID;

@IfModLoaded("reactions")
@Pseudo
@Mixin(targets = "me.tochuuu.reactions.client.PlayerEyeRenderLayer", remap = false)
public class MixinReactionsFace {
    @Unique private static final String FLASHBACK_SUBMIT = "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/AvatarRenderState;FF)V";
    @Unique private UUID flashback$reactionActor;

    @WrapMethod(method = FLASHBACK_SUBMIT, require = 0)
    private void flashback$selectActor(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state,
                                       float limbSwing, float limbAmount, Operation<Void> original) {
        var previous = this.flashback$reactionActor;
        this.flashback$reactionActor = ((AnimationActorState) state).flashback$getAnimationActor();
        try {
            original.call(pose, collector, light, state, limbSwing, limbAmount);
        } finally {
            this.flashback$reactionActor = previous;
        }
    }

    @WrapOperation(method = FLASHBACK_SUBMIT, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getId()I"), require = 0)
    private int flashback$recordedOwnerUsesOwnEyeSettings(LocalPlayer viewer, Operation<Integer> original,
                                                          @Local(argsOnly = true) AvatarRenderState state) {
        var server = Flashback.getReplayServer();
        if (server != null && state.id == server.getLocalPlayerId()) {
            return state.id;
        }
        return original.call(viewer);
    }

    @WrapOperation(method = FLASHBACK_SUBMIT, at = @At(value = "INVOKE",
        target = "Lme/tochuuu/reactions/client/PlayerEyeRenderLayer;submitAnimatedEyebrow(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/rendertype/RenderType;IILme/tochuuu/reactions/client/PlayerEyeRenderLayer$EyeSettings;IILme/tochuuu/reactions/client/ReactionsClientConfig$EyeSkinLayer;Lme/tochuuu/reactions/client/PlayerEyeRenderLayer$EyeExpression;ZZ)V", ordinal = 0),
        require = 0)
    private void flashback$leftBrow(PoseStack pose, SubmitNodeCollector collector, RenderType type, int light, int overlay,
                                    @Coerce Object eyes, int x, int y, @Coerce Object layer, @Coerce Object expression,
                                    boolean widened, boolean raised, Operation<Void> original) {
        flashback$brow(Track.REACTION_LEFT_BROW, pose, collector, type, light, overlay, eyes, x, y, layer, expression,
            widened, raised, original);
    }

    @WrapOperation(method = FLASHBACK_SUBMIT, at = @At(value = "INVOKE",
        target = "Lme/tochuuu/reactions/client/PlayerEyeRenderLayer;submitAnimatedEyebrow(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/rendertype/RenderType;IILme/tochuuu/reactions/client/PlayerEyeRenderLayer$EyeSettings;IILme/tochuuu/reactions/client/ReactionsClientConfig$EyeSkinLayer;Lme/tochuuu/reactions/client/PlayerEyeRenderLayer$EyeExpression;ZZ)V", ordinal = 1),
        require = 0)
    private void flashback$rightBrow(PoseStack pose, SubmitNodeCollector collector, RenderType type, int light, int overlay,
                                     @Coerce Object eyes, int x, int y, @Coerce Object layer, @Coerce Object expression,
                                     boolean widened, boolean raised, Operation<Void> original) {
        flashback$brow(Track.REACTION_RIGHT_BROW, pose, collector, type, light, overlay, eyes, x, y, layer, expression,
            widened, raised, original);
    }

    @WrapOperation(method = FLASHBACK_SUBMIT, at = @At(value = "INVOKE",
        target = "Lme/tochuuu/reactions/client/PlayerEyeRenderLayer;submitLayeredEye(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/rendertype/RenderType;IIIIIIIILme/tochuuu/reactions/client/ReactionsClientConfig$EyeSkinLayer;Lme/tochuuu/reactions/client/ReactionsClientConfig$EyeSkinLayer;Lme/tochuuu/reactions/client/PlayerEyeRenderLayer$EyeExpression;Lme/tochuuu/reactions/client/PlayerEyeRenderLayer$EyeLook;Lme/tochuuu/reactions/client/PlayerEyeRenderLayer$EyeSide;ZIZ)V"),
        require = 0)
    private void flashback$recordEye(PoseStack pose, SubmitNodeCollector collector, RenderType type, int light, int overlay,
                                     int x, int y, int lidX, int lidY, int width, int height, @Coerce Object layer,
                                     @Coerce Object lidLayer, @Coerce Object expression, @Coerce Object gaze, @Coerce Object side,
                                     boolean hurt, int lidColor, boolean textured, Operation<Void> original) {
        var track = ((Enum<?>)side).name().equals("LEFT") ? Track.REACTION_LEFT_EYE : Track.REACTION_RIGHT_EYE;
        float[] state = flashback$expression(track, (Enum<?>)expression, (Enum<?>)gaze, hurt, false);
        original.call(pose, collector, type, light, overlay, x, y, lidX, lidY, width, height, layer, lidLayer,
            state == null ? expression : flashback$enum((Enum<?>)expression, (int)state[0]),
            state == null ? gaze : flashback$enum((Enum<?>)gaze, (int)state[1]), side,
            state == null ? hurt : state[2] != 0, lidColor, textured);
    }

    @WrapOperation(method = FLASHBACK_SUBMIT, at = @At(value = "INVOKE",
        target = "Lme/tochuuu/reactions/client/PlayerEyeRenderLayer;submitLayeredEmissiveEye(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/rendertype/RenderType;IIIILme/tochuuu/reactions/client/ReactionsClientConfig$EyeSkinLayer;Lme/tochuuu/reactions/client/PlayerEyeRenderLayer$EyeExpression;Lme/tochuuu/reactions/client/PlayerEyeRenderLayer$EyeLook;Lme/tochuuu/reactions/client/PlayerEyeRenderLayer$EyeSide;ZZ)V"),
        require = 0)
    private void flashback$recordEmissiveEye(PoseStack pose, SubmitNodeCollector collector, RenderType type, int x, int y,
                                             int width, int height, @Coerce Object layer, @Coerce Object expression,
                                             @Coerce Object gaze, @Coerce Object side, boolean hurt, boolean surprise,
                                             Operation<Void> original) {
        var track = ((Enum<?>)side).name().equals("LEFT") ? Track.REACTION_LEFT_GLOW : Track.REACTION_RIGHT_GLOW;
        float[] state = flashback$expression(track, (Enum<?>)expression, (Enum<?>)gaze, hurt, surprise);
        original.call(pose, collector, type, x, y, width, height, layer,
            state == null ? expression : flashback$enum((Enum<?>)expression, (int)state[0]),
            state == null ? gaze : flashback$enum((Enum<?>)gaze, (int)state[1]), side,
            state == null ? hurt : state[2] != 0, state == null ? surprise : state[3] != 0);
    }

    @Unique
    private float[] flashback$expression(Track track, Enum<?> expression, Enum<?> gaze, boolean hurt, boolean surprise) {
        var actor = this.flashback$reactionActor;
        if (actor == null || Flashback.RECORDER == null && !Flashback.isInReplay()) return null;
        if (Flashback.isInReplay()) {
            var sample = RecordedEntityAnimation.latest(actor, track, CameraStateHandler.currentReplaySampleTime(0), 1);
            return sample != null && sample.values().length == 4 ? sample.values() : null;
        }
        RecordedEntityAnimation.capture(actor, track, "", false, expression.ordinal(), gaze.ordinal(), hurt ? 1 : 0, surprise ? 1 : 0);
        return null;
    }

    @Unique
    private void flashback$brow(Track track, PoseStack pose, SubmitNodeCollector collector, RenderType type, int light, int overlay,
                                 Object eyes, int x, int y, Object layer, Object expression, boolean widened, boolean raised,
                                 Operation<Void> original) {
        var actor = this.flashback$reactionActor;
        if (actor != null && Flashback.isInReplay()) {
            var sample = RecordedEntityAnimation.latest(actor, track, CameraStateHandler.currentReplaySampleTime(0), 1);
            if (sample != null && sample.values().length == 3) {
                expression = flashback$enum((Enum<?>)expression, (int)sample.values()[0]);
                widened = sample.values()[1] != 0;
                raised = sample.values()[2] != 0;
            }
        } else if (actor != null && Flashback.RECORDER != null) {
            RecordedEntityAnimation.capture(actor, track, "", false, ((Enum<?>)expression).ordinal(), widened ? 1 : 0, raised ? 1 : 0);
        }
        original.call(pose, collector, type, light, overlay, eyes, x, y, layer, expression, widened, raised);
    }

    @Unique
    private static Object flashback$enum(Enum<?> current, int ordinal) {
        var constants = current.getDeclaringClass().getEnumConstants();
        return ordinal >= 0 && ordinal < constants.length ? constants[ordinal] : current;
    }
}
