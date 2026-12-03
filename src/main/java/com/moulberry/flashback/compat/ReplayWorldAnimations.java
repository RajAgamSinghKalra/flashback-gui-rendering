package com.moulberry.flashback.compat;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.packet.ReplayBlockAnimationTime;
import com.moulberry.flashback.playback.ReplayServer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.block.state.BlockState;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.Map;

public final class ReplayWorldAnimations {
    public static final boolean INSTALLED = FabricLoader.getInstance().isModLoaded("fwa");
    private static final AnimationFields ANIMATIONS = findAnimationFields();
    private static final MeshHooks MESH_HOOKS = findMeshHooks();
    private static int replayTick;
    private static boolean stamped;
    private static boolean applyingBlockPacket;

    private record AnimationFields(Field container, Field map) {}
    private record MeshHooks(Map<?, ?> animations, Method hide, Method invisibleModel) {}

    public static void receive(Minecraft client, ReplayBlockAnimationTime sample) {
        replayTick = sample.tick();
        stamped = true;
        if (sample.reset()) reset(client);
    }

    public static double blockUpdateTick(double fallback) {
        return applyingBlockPacket && stamped ? replayTick : fallback;
    }

    public static void withBlockPacket(Minecraft client, Runnable apply) {
        if (!client.isSameThread() || !Flashback.isInReplay()) {
            apply.run();
            return;
        }
        boolean previous = applyingBlockPacket;
        applyingBlockPacket = true;
        try {
            apply.run();
        } finally {
            applyingBlockPacket = previous;
        }
    }

    public static double visualTick(ReplayServer replay) {
        return Flashback.EXPORT_JOB == null ? replay.getPartialReplayTick() : Flashback.EXPORT_JOB.getCurrentTickDouble();
    }

    public static BlockStateModel replaceAnimatedMesh(BlockStateModel model, BlockState state, BlockPos pos) {
        if (MESH_HOOKS == null || !Flashback.isInReplay()) return model;
        try {
            if (MESH_HOOKS.animations().containsKey(pos) && (boolean) MESH_HOOKS.hide().invoke(null, pos)) {
                return (BlockStateModel) MESH_HOOKS.invisibleModel().invoke(null, model, state);
            }
            return model;
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException("Fancy World Animations could not build its replay mesh", ex);
        }
    }

    public static void disconnected() {
        stamped = false;
    }

    private static void reset(Minecraft client) {
        if (ANIMATIONS == null || client.level == null) return;
        try {
            Object animationContainer = ANIMATIONS.container().get(null);
            var animations = (Map<?, ?>) ANIMATIONS.map().get(animationContainer);
            var sections = new HashSet<SectionPos>();
            for (Object key : animations.keySet()) {
                if (key instanceof BlockPos block) sections.add(SectionPos.of(block));
            }
            animations.clear();
            // Old models may have baked holes where FWA was supplying geometry.
            for (SectionPos section : sections) {
                client.levelExtractor.setSectionDirtyWithNeighbors(section.x(), section.y(), section.z());
            }
        } catch (ReflectiveOperationException | LinkageError ex) {
            Flashback.LOGGER.warn("Could not reset Fancy World Animations for a replay checkpoint", ex);
        }
    }

    private static AnimationFields findAnimationFields() {
        if (!INSTALLED) return null;
        try {
            var container = Class.forName("fr.madu59.fwa.FancyWorldAnimationsClient", false,
                ReplayWorldAnimations.class.getClassLoader()).getField("animations");
            return new AnimationFields(container, container.getType().getField("animations"));
        } catch (ReflectiveOperationException | LinkageError ex) {
            Flashback.LOGGER.warn("Could not bind Fancy World Animations' replay checkpoint support", ex);
            return null;
        }
    }

    private static MeshHooks findMeshHooks() {
        if (ANIMATIONS == null) return null;
        try {
            Class<?> client = ANIMATIONS.container().getDeclaringClass();
            Class<?> renderer = Class.forName("fr.madu59.fwa.rendering.AnimationRenderer", false, client.getClassLoader());
            var animations = (Map<?, ?>) ANIMATIONS.map().get(ANIMATIONS.container().get(null));
            return new MeshHooks(animations,
                client.getMethod("shouldCancelBlockRendering", BlockPos.class),
                renderer.getMethod("getInvisibleModel", BlockStateModel.class, BlockState.class));
        } catch (ReflectiveOperationException | LinkageError ex) {
            Flashback.LOGGER.warn("Could not bind Fancy World Animations' Sodium replay mesh support", ex);
            return null;
        }
    }
}
