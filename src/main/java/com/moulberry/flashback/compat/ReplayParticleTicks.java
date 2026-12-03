package com.moulberry.flashback.compat;

import com.moulberry.flashback.Flashback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.function.Consumer;

/** Runs the particle lifecycle normally supplied by Minecraft.runTick. */
public final class ReplayParticleTicks {
    private static final @Nullable AsyncParticles ASYNC_PARTICLES = loadAsyncParticles();
    private static boolean steppingReplay;

    private record AsyncParticles(Object ticker, Method preTick, Method postTick, Object tickTasks,
                                  Method waitForCompletion, Consumer<Exception> onTickFailure) {}

    public static void tick(Minecraft client) {
        var async = ASYNC_PARTICLES;
        boolean previous = steppingReplay;
        steppingReplay = true;
        try {
            if (async == null) {
                client.tick();
                if (allowAsyncTick(client)) ReplayMenuCompatibility.updateTrailHistory(false);
                return;
            }
            invoke(async.preTick, async.ticker, true);
            try {
                client.tick();
                if (allowAsyncTick(client)) ReplayMenuCompatibility.updateTrailHistory(false);
            } finally {
                invoke(async.postTick, async.ticker);
            }
        } finally {
            steppingReplay = previous;
        }
        // Offline frames can be rendered immediately after a tick. Rejoin the
        // completed simulation before extraction or the next seek clears it.
        await();
    }

    public static boolean allowAsyncTick(Minecraft client) {
        var replay = Flashback.getReplayServer();
        if (replay == null) return true;
        if (client.level == null) return false;
        if (!Flashback.isExporting() && steppingReplay) return true;
        return (Flashback.isExporting() || !replay.replayPaused) && client.level.tickRateManager().runsNormally();
    }

    public static void await() {
        var async = ASYNC_PARTICLES;
        if (async != null) invoke(async.waitForCompletion, async.tickTasks, async.onTickFailure);
    }

    public static void clear(Minecraft client) {
        await();
        client.particleEngine.clearParticles();
        ReplayEnvironment.clearParticleCaches();
        ReplayPhysics.clear(client);
        ReplayMenuCompatibility.clearTransientEffects();
        ReplayMenuCompatibility.updateTrailHistory(true);
    }

    private static @Nullable AsyncParticles loadAsyncParticles() {
        if (!FabricLoader.getInstance().isModLoaded("asyncparticles")) return null;
        try {
            var type = Class.forName("fun.qu_an.minecraft.asyncparticles.client.core.particle.tick.AsyncTickBehavior");
            Object ticker = type.getMethod("getInstance").invoke(null);
            Object tasks = type.getMethod("getTickTaskManager").invoke(ticker);
            Object errors = type.getMethod("getExceptionHandler").invoke(ticker);
            Method onFailure = errors.getClass().getMethod("tickExceptionally", Throwable.class);
            return new AsyncParticles(ticker, type.getMethod("preTick", boolean.class), type.getMethod("postTick"), tasks,
                tasks.getClass().getMethod("waitForCompletion", Consumer.class), error -> invoke(onFailure, errors, error));
        } catch (ReflectiveOperationException | LinkageError e) {
            Flashback.LOGGER.warn("Could not bind AsyncParticles' replay tick lifecycle", e);
            return null;
        }
    }

    private static void invoke(Method method, Object instance, Object... args) {
        try {
            method.invoke(instance, args);
        } catch (InvocationTargetException e) {
            if (e.getCause() instanceof RuntimeException runtime) throw runtime;
            if (e.getCause() instanceof Error error) throw error;
            throw new IllegalStateException("AsyncParticles replay tick failed", e.getCause());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("AsyncParticles replay tick failed", e);
        }
    }
}
