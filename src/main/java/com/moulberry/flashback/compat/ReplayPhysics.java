package com.moulberry.flashback.compat;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.exporting.ExportJob;
import com.moulberry.flashback.packet.FlashbackPhysicsItems;
import com.moulberry.flashback.playback.ReplayServer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.item.ItemEntity;
import org.jetbrains.annotations.Nullable;

import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;

/** Coordinates Physics Mod's native simulations with replay and export time. */
public final class ReplayPhysics {
    private static final double SECONDS_PER_TICK = 0.05;
    private static final @Nullable NativePhysics PHYSICS = bind();
    private static WeakReference<ReplayServer> replayIdentity = new WeakReference<>(null);
    private static WeakReference<ExportJob> exportIdentity = new WeakReference<>(null);
    private static int seekGeneration;
    private static double lastTick = Double.NaN;
    private static double frameSeconds;

    private record NativePhysics(Method instances, Method instance, Method world, Method update, Method destroy, Field speed,
                                 Method hasItemPhysics, Method setItemRotation) {}

    public interface ItemRotation {
        void flashback$setPhysicsRotation(float rotation);
        float flashback$getPhysicsRotation(float partialTick);
    }

    public static boolean isAvailable() {
        return PHYSICS != null;
    }

    public static double currentTick(ReplayServer replay) {
        return currentTick(replay, activeExport());
    }

    private static double currentTick(ReplayServer replay, @Nullable ExportJob export) {
        if (export == null) return replay.getPartialReplayTick();
        if (export.isPreparingSimulation()) return replay.getReplayTick();
        return export.getSettings().startTick() + export.getCurrentTickDouble();
    }

    private static @Nullable ExportJob activeExport() {
        var export = Flashback.EXPORT_JOB;
        return export != null && export.isRunning() ? export : null;
    }

    public static void beginFrame(ReplayServer replay) {
        var export = activeExport();
        // Export freeze keyframes can slow client simulation while the server timeline advances.
        double tick = export == null || export.isPreparingSimulation()
            ? currentTick(replay, export) : export.getCurrentClientTickDouble();
        int generation = replay.getSeekGeneration();
        boolean continuous = replayIdentity.get() == replay && exportIdentity.get() == export
            && seekGeneration == generation && replay.doClientRendering() && (export != null || !replay.replayPaused);
        frameSeconds = continuous && Double.isFinite(lastTick) && Double.isFinite(tick)
            ? Math.max(0.0, tick - lastTick) * SECONDS_PER_TICK : 0.0;
        if (replayIdentity.get() != replay) replayIdentity = new WeakReference<>(replay);
        if (exportIdentity.get() != export) exportIdentity = new WeakReference<>(export);
        seekGeneration = generation;
        lastTick = replay.doClientRendering() ? tick : Double.NaN;
    }

    public static double frameSeconds() {
        return frameSeconds;
    }

    public static @Nullable FlashbackPhysicsItems captureItems(ClientLevel level, boolean snapshot) {
        if (!hasItemPhysics()) return null;
        Map<Integer, Float> rotations = new HashMap<>();
        for (var entity : level.entitiesForRendering()) {
            if (entity instanceof ItemEntity item && Float.isFinite(item.flyDist)
                && (snapshot || item.flyDist != 0f || item.onGround())) {
                rotations.put(item.getId(), item.flyDist);
                if (rotations.size() == FlashbackPhysicsItems.MAX_ITEMS) break;
            }
        }
        return rotations.isEmpty() ? null : new FlashbackPhysicsItems(rotations);
    }

    private static boolean hasItemPhysics() {
        if (PHYSICS == null) return false;
        try {
            return (boolean) PHYSICS.hasItemPhysics().invoke(null);
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException("Could not read Physics Mod's item settings", ex);
        }
    }

    public static void setItemRenderRotation(Object state, float rotation) {
        if (PHYSICS == null || !PHYSICS.setItemRotation().getDeclaringClass().isInstance(state)) return;
        try {
            PHYSICS.setItemRotation().invoke(state, rotation);
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException("Could not restore the recorded Physics Mod item rotation", ex);
        }
    }

    public static void clear(Minecraft client) {
        lastTick = Double.NaN;
        frameSeconds = 0.0;
        if (PHYSICS == null || client.level == null || !Flashback.isInReplay()) return;
        try {
            var instances = (Map<?, ?>) PHYSICS.instances().invoke(null);
            Object mod = instances.get(client.level);
            if (mod != null) {
                PHYSICS.destroy().invoke(PHYSICS.world().invoke(mod));
                instances.remove(client.level, mod);
            }
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException("Could not clear the replay's Physics Mod world", ex);
        }
    }

    public static void advanceUnrenderedTick(Minecraft client) {
        if (PHYSICS == null || client.level == null || !Flashback.isInReplay()) return;
        var tickRate = client.level.tickRateManager();
        boolean wasFrozen = tickRate.isFrozen();
        try {
            Object mod = PHYSICS.instance().invoke(null, client.level);
            if (wasFrozen) tickRate.setFrozen(false);
            PHYSICS.update().invoke(PHYSICS.world().invoke(mod), SECONDS_PER_TICK * PHYSICS.speed().getFloat(null));
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException("Could not step Physics Mod during replay warmup", ex);
        } finally {
            if (wasFrozen) tickRate.setFrozen(true);
        }
    }

    private static @Nullable NativePhysics bind() {
        if (!FabricLoader.getInstance().isModLoaded("physicsmod")) return null;
        try {
            var mod = Class.forName("net.diebuddies.physics.PhysicsMod", false, ReplayPhysics.class.getClassLoader());
            var config = Class.forName("net.diebuddies.config.ConfigClient", false, ReplayPhysics.class.getClassLoader());
            var itemState = Class.forName("net.diebuddies.minecraft.ItemEntityRenderStatePhysics", false, ReplayPhysics.class.getClassLoader());
            var world = mod.getMethod("getPhysicsWorld");
            return new NativePhysics(mod.getMethod("getInstances"), mod.getMethod("getInstance", ClientLevel.class), world,
                world.getReturnType().getMethod("update", double.class),
                world.getReturnType().getMethod("destroy"), config.getField("playbackSpeed"), config.getMethod("hasItemPhysics"),
                itemState.getMethod("physicsmod$rotation", float.class));
        } catch (ReflectiveOperationException | LinkageError ex) {
            Flashback.LOGGER.warn("Could not bind Physics Mod's replay warmup", ex);
            return null;
        }
    }
}
