package com.moulberry.flashback.compat;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.visuals.CameraStateHandler;
import com.moulberry.flashback.visuals.RecordedEntityAnimation;
import com.moulberry.flashback.visuals.RecordedEntityAnimation.Track;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Avatar;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.WeakHashMap;

public final class BetterCombatReplay {
    private static boolean available = FabricLoader.getInstance().isModLoaded("bettercombat");
    private static final Identifier ATTACK = Identifier.fromNamespaceAndPath("bettercombat", "attack");
    private static final WeakHashMap<Object, Playback> playback = new WeakHashMap<>();
    private static final WeakHashMap<Avatar, String> liveClips = new WeakHashMap<>();
    private static @Nullable Adapter adapter;
    private static boolean rebuilding;

    private record Playback(RecordedEntityAnimation.Sample event, int tick, float fraction, int seekGeneration,
                            float nativePhase) {}

    private record Adapter(Method getLayer, Method play, Method stop, Method tick, Method setup, Method reset,
                           Method partialTick, Method copyData, Constructor<?> data, Field speed, Field delta, Field shiftedDelta,
                           Method manager, Method transition, Field progress, Field transitionDirection, Method cameraPass,
                           Method renderPass, Method avatar, Object[] hands) {
        static Adapter create() throws ReflectiveOperationException {
            var pal = Class.forName("com.zigythebird.playeranim.api.PlayerAnimationAccess");
            var animatable = Class.forName("net.bettercombat.client.animation.PlayerAttackAnimatable");
            var hand = Class.forName("net.bettercombat.logic.AnimatedHand");
            var context = Class.forName("com.zigythebird.playeranimcore.animation.AnimationData");
            var controller = Class.forName("com.zigythebird.playeranimcore.animation.AnimationController");
            var playerController = Class.forName("com.zigythebird.playeranim.animation.PlayerAnimationController");
            var stack = Class.forName("net.bettercombat.client.animation.AttackAnimationStack");
            var speedType = Class.forName("com.zigythebird.playeranimcore.animation.layered.modifier.SpeedModifier");
            var managerType = Class.forName("com.zigythebird.playeranim.animation.AvatarAnimManager");
            var avatarState = Class.forName("com.zigythebird.playeranim.accessors.IAvatarAnimationState");
            var util = Class.forName("com.zigythebird.playeranim.util.ClientUtil");
            Field delta = speedType.getDeclaredField("delta");
            Field shiftedDelta = speedType.getDeclaredField("shiftedDelta");
            delta.setAccessible(true);
            shiftedDelta.setAccessible(true);
            Field progress = managerType.getDeclaredField("firstPersonTransitionProgress");
            Field transitionDirection = managerType.getDeclaredField("firstPersonTransitioningToPAL");
            progress.setAccessible(true);
            transitionDirection.setAccessible(true);
            return new Adapter(pal.getMethod("getPlayerAnimationLayer", Avatar.class, Identifier.class),
                animatable.getMethod("playAttackAnimation", String.class, hand, float.class, float.class),
                animatable.getMethod("stopAttackAnimation", float.class), controller.getMethod("tick", context),
                controller.getMethod("setupAnim", context), controller.getMethod("forceAnimationReset"),
                context.getMethod("setPartialTick", float.class), context.getMethod("copy"),
                context.getConstructor(float.class, float.class, boolean.class),
                stack.getField("speed"), delta, shiftedDelta, pal.getMethod("getPlayerAnimManager", Avatar.class),
                managerType.getMethod("isFirstPersonTransitioningToPAL"), progress, transitionDirection,
                util.getMethod("shouldBeFirstPersonPass"), avatarState.getMethod("playerAnimLib$isFirstPersonPass"),
                playerController.getMethod("getAvatar"), hand.getEnumConstants());
        }
    }

    private BetterCombatReplay() {}

    public static boolean recordTrigger(AbstractClientPlayer actor, String clip, int hand, float length, float upswing) {
        if (Flashback.isInReplay()) {
            return !rebuilding && !RecordedEntityAnimation.samples(new RecordedEntityAnimation.Key(actor.getUUID(), Track.BETTER_COMBAT),
                CameraStateHandler.currentReplaySampleTime(0)).isEmpty();
        }
        if (clip.isEmpty()) {
            if (liveClips.remove(actor) == null) return false;
        } else liveClips.put(actor, clip);
        RecordedEntityAnimation.capture(actor.getUUID(), Track.BETTER_COMBAT, clip, true, hand, length, upswing);
        return false;
    }

    public static boolean overrideTick(Object layer) {
        return !rebuilding && Flashback.isInReplay() && playback.containsKey(layer);
    }

    public static boolean isCameraModel(AvatarRenderState state) {
        if (!available || adapter == null || !Flashback.isInReplay()) return false;
        try {
            return adapter.renderPass.getDeclaringClass().isInstance(state) && (boolean)adapter.renderPass.invoke(state);
        } catch (ReflectiveOperationException | RuntimeException error) {
            fail(error);
            return false;
        }
    }

    public static boolean ownsFirstPersonHands() {
        if (!available || adapter == null || !Flashback.isInReplay()) return false;
        try {
            return (boolean)adapter.cameraPass.invoke(null);
        } catch (ReflectiveOperationException | RuntimeException error) {
            fail(error);
            return false;
        }
    }

    public static void captureFirstPerson(AbstractClientPlayer player) {
        if (!available || Flashback.RECORDER == null) return;
        try {
            if (adapter == null) adapter = Adapter.create();
            Object manager = adapter.manager.invoke(null, player);
            RecordedEntityAnimation.capture(player.getUUID(), Track.BETTER_COMBAT_FIRST_PERSON, "", false,
                adapter.progress.getFloat(manager), (boolean)adapter.transition.invoke(manager) ? 1 : 0);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            fail(error);
        }
    }

    public static Object withReplayFraction(Object layer, Object data) {
        if (rebuilding || !Flashback.isInReplay() || adapter == null) return data;
        var state = playback.get(layer);
        if (state == null) return data;
        try {
            Object copy = adapter.copyData.invoke(data);
            adapter.partialTick.invoke(copy, state.fraction);
            return copy;
        } catch (ReflectiveOperationException | RuntimeException error) {
            fail(error);
            return data;
        }
    }

    public static float animationPhase(Object layer, float nativePhase) {
        if (rebuilding || !available || adapter == null || !adapter.speed.getDeclaringClass().isInstance(layer)) return nativePhase;
        if (Flashback.isInReplay()) {
            var state = playback.get(layer);
            return state != null && Float.isFinite(state.nativePhase) ? state.nativePhase : nativePhase;
        }
        if (Flashback.RECORDER != null) {
            try {
                var actor = (Avatar)adapter.avatar.invoke(layer);
                String clip = liveClips.get(actor);
                if (clip != null) RecordedEntityAnimation.capture(actor.getUUID(), Track.BETTER_COMBAT_PHASE, clip, false, nativePhase);
            } catch (ReflectiveOperationException | RuntimeException error) {
                fail(error);
            }
        }
        return nativePhase;
    }

    public static float replayedPhase(Object layer, float nativePhase) {
        if (rebuilding || !Flashback.isInReplay()) return nativePhase;
        var state = playback.get(layer);
        return state != null && Float.isFinite(state.nativePhase) ? state.nativePhase : nativePhase;
    }

    public static void apply(Minecraft minecraft, float partialTick) {
        if (!available || minecraft.level == null || !Flashback.isInReplay()) return;
        double time = CameraStateHandler.currentReplaySampleTime(partialTick);
        var server = Flashback.getReplayServer();
        if (server == null) return;
        try {
            if (adapter == null) adapter = Adapter.create();
            rebuilding = true;
            for (AbstractClientPlayer player : minecraft.level.players()) {
                if (player == minecraft.player) continue;
                restore(player, time, server.getSeekGeneration());
            }
            if (minecraft.getCameraEntity() instanceof AbstractClientPlayer actor && actor != minecraft.player) {
                var sample = RecordedEntityAnimation.latest(actor.getUUID(), Track.BETTER_COMBAT_FIRST_PERSON, time, 1);
                if (sample != null && sample.values().length == 2) {
                    var manager = adapter.manager.invoke(null, actor);
                    adapter.progress.setFloat(manager, net.minecraft.util.Mth.clamp(sample.values()[0], 0f, 1f));
                    adapter.transitionDirection.setBoolean(manager, sample.values()[1] != 0);
                }
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            fail(error);
        } finally {
            rebuilding = false;
        }
    }

    private static void restore(AbstractClientPlayer player, double time, int generation) throws ReflectiveOperationException {
        var event = RecordedEntityAnimation.latest(player.getUUID(), Track.BETTER_COMBAT, time, 160);
        var a = adapter;
        var layer = a.getLayer.invoke(null, player, ATTACK);
        if (layer == null) return;
        var previous = playback.get(layer);
        if (event == null || event.variant().isEmpty() || event.values().length != 3
            || time - event.time() > event.values()[1] + 2.0) {
            if (previous != null) {
                a.stop.invoke(player, 0f);
                playback.remove(layer);
            }
            return;
        }
        int hand = (int)event.values()[0];
        if (hand < 0 || hand >= a.hands.length || event.values()[1] <= 0 || event.values()[2] <= 0 || event.values()[2] >= 1) return;
        float elapsed = (float)Math.max(0, time - event.time());
        int ticks = (int)elapsed;
        int completed = previous == null ? 0 : previous.tick;
        boolean reset = previous == null || previous.event != event || previous.seekGeneration != generation
            || ticks < completed || ticks - completed > 1 || ticks == completed && elapsed - ticks < previous.fraction;
        if (reset) {
            a.stop.invoke(player, 0f);
            var speed = a.speed.get(layer);
            a.delta.setFloat(speed, 0f);
            a.shiftedDelta.setFloat(speed, 0f);
            a.play.invoke(player, event.variant(), a.hands[hand], event.values()[1], event.values()[2]);
            a.reset.invoke(layer);
            completed = 0;
        }
        if (reset || previous.tick != ticks || previous.fraction != elapsed - ticks) {
            var data = a.data.newInstance((float)player.getDeltaMovement().horizontalDistance(), 0f, false);
            while (completed++ < ticks) {
                a.partialTick.invoke(data, 0f);
                a.setup.invoke(layer, data);
                a.tick.invoke(layer, data);
            }
            a.partialTick.invoke(data, elapsed - ticks);
            a.setup.invoke(layer, data);
        }
        float[] recorded = RecordedEntityAnimation.pose(player.getUUID(), Track.BETTER_COMBAT_PHASE, event.variant(), 1);
        playback.put(layer, new Playback(event, ticks, elapsed - ticks, generation, recorded == null ? Float.NaN : recorded[0]));
    }

    private static void fail(Throwable error) {
        if (available) Flashback.LOGGER.warn("Better Combat replay animation unavailable", error);
        available = false;
        playback.clear();
    }
}
