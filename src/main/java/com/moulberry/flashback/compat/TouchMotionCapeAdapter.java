package com.moulberry.flashback.compat;

import net.minecraft.client.model.geom.ModelPart;
import org.joml.Matrix4f;

import java.lang.reflect.Method;
import java.util.UUID;
import java.util.function.Function;

/** Adapts the CapeFollow contract used by Moves to Touch'n Motion's 1.0.5 cape implementation. */
public final class TouchMotionCapeAdapter {
    private TouchMotionCapeAdapter() {}

    private static final class Current {
        private static final Method POSE;
        private static final Method KEEP;
        private static final Method CARRY;

        static {
            try {
                Class<?> type = Class.forName("strm.touchnmotion.cape.CapeAndElytra");
                POSE = type.getMethod("pose", ModelPart.class);
                KEEP = type.getDeclaredMethod("keep", UUID.class, Matrix4f.class, ModelPart.class);
                CARRY = type.getDeclaredMethod("carry", UUID.class, Function.class, Matrix4f.class);
                KEEP.setAccessible(true);
                CARRY.setAccessible(true);
            } catch (ReflectiveOperationException e) {
                throw new ExceptionInInitializerError(e);
            }
        }
    }

    public static Matrix4f pose(ModelPart part) throws ReflectiveOperationException {
        return part == null ? null : (Matrix4f)Current.POSE.invoke(null, part);
    }

    public static void keep(UUID player, Matrix4f base, ModelPart body) throws ReflectiveOperationException {
        if (base != null && body != null) Current.KEEP.invoke(null, player, new Matrix4f(base), body);
    }

    public static void carry(UUID player, Function<String, ModelPart> parts, Matrix4f base, Matrix4f ignored)
            throws ReflectiveOperationException {
        Current.CARRY.invoke(null, player, parts, base);
    }
}
