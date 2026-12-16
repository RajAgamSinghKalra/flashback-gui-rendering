package com.moulberry.flashback.compat;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.visuals.CameraStateHandler;
import com.moulberry.flashback.visuals.RecordedEntityAnimation;
import com.moulberry.flashback.visuals.RecordedEntityAnimation.Track;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.CatRenderState;
import net.minecraft.world.entity.animal.feline.Cat;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.UUID;

public final class PlayfulCatsReplay {
    private static Access access;
    private static boolean unavailable;

    private PlayfulCatsReplay() {}

    public static void recordStart(int entityId, int animation) {
        if (Flashback.RECORDER == null || Flashback.isInReplay()) return;
        var level = Minecraft.getInstance().level;
        if (level != null && level.getEntity(entityId) instanceof Cat cat) {
            RecordedEntityAnimation.capture(cat.getUUID(), Track.PLAYFUL_CAT_EVENT, "", true, animation);
        }
    }

    public static void apply(Cat cat, CatRenderState state) {
        if (unavailable || Flashback.RECORDER == null && !Flashback.isInReplay()) return;
        try {
            if (access == null) access = new Access();
            UUID id = cat.getUUID();
            if (Flashback.isInReplay()) {
                double time = CameraStateHandler.currentReplaySampleTime(0);
                var sample = RecordedEntityAnimation.latest(id, Track.PLAYFUL_CAT_POSE, time, 1.25);
                if (sample != null && sample.values().length == 2) {
                    int animation = (int) sample.values()[0];
                    applyPose(cat, state, animation, sample.values()[1] + (time - sample.time()) / 20.0);
                    return;
                }
                var trigger = RecordedEntityAnimation.latest(id, Track.PLAYFUL_CAT_EVENT, time, 1200);
                if (trigger != null && trigger.values().length == 1) {
                    applyPose(cat, state, (int) trigger.values()[0], (time - trigger.time()) / 20.0);
                } else if (Flashback.getReplayServer().getMetadata().immersedModTimeline) {
                    access.set.invoke(state, 0, 0.0, cat.isBaby());
                }
            } else {
                int animation = (int) access.animation.invoke(state);
                double phase = (double) access.time.invoke(state);
                RecordedEntityAnimation.capture(id, Track.PLAYFUL_CAT_POSE, "", false, animation, (float) phase);
            }
        } catch (ReflectiveOperationException | LinkageError exception) {
            unavailable = true;
            Flashback.LOGGER.warn("Could not access Playful Cats animation state", exception);
        }
    }

    private static void applyPose(Cat cat, CatRenderState state, int id, double seconds) throws ReflectiveOperationException {
        var clip = access.clip.invoke(null, id, cat.isBaby());
        if (clip != null) {
            double duration = access.length.getDouble(clip);
            if (duration > 0 && access.loop.getBoolean(clip)) seconds %= duration;
            else if (seconds > duration + 0.25) id = 0;
        } else {
            id = 0;
        }
        access.set.invoke(state, id, id == 0 ? 0.0 : Math.max(0.0, seconds), cat.isBaby());
    }

    private static final class Access {
        final Method animation, time, set, clip;
        final Field length, loop;

        Access() throws ReflectiveOperationException {
            var state = Class.forName("dev.playfulcats.client.PcAnimState");
            animation = state.getMethod("pc$anim");
            time = state.getMethod("pc$time");
            set = state.getMethod("pc$set", int.class, double.class, boolean.class);
            clip = Class.forName("dev.playfulcats.client.AnimationLibrary").getMethod("byVisual", int.class, boolean.class);
            length = clip.getReturnType().getDeclaredField("length");
            loop = clip.getReturnType().getDeclaredField("loop");
            length.setAccessible(true);
            loop.setAccessible(true);
        }
    }
}
