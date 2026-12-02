package com.moulberry.flashback.compat;

import net.minecraft.client.model.geom.ModelPart;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

import java.lang.reflect.Method;

/** Access Punchy's optional ModelPart extension without linking to its JAR. */
public final class PunchyPartTransforms {
    private static final Method GET;
    private static final Method SET;

    static {
        Method get = null;
        Method set = null;
        try {
            Class<?> type = Class.forName("punchy.client.access.TransformablePart");
            get = type.getMethod("punchy\u0024getExplicitTransform");
            set = type.getMethod("punchy\u0024setExplicitTransform", Matrix4f.class);
        } catch (ReflectiveOperationException | LinkageError ignored) {
        }
        GET = get;
        SET = set;
    }

    private PunchyPartTransforms() {}

    public static @Nullable Matrix4f get(ModelPart part) {
        if (GET == null || !GET.getDeclaringClass().isInstance(part)) return null;
        try {
            return (Matrix4f)GET.invoke(part);
        } catch (ReflectiveOperationException ignored) {
            return null;
        }
    }

    public static void set(ModelPart part, Matrix4f transform) {
        if (SET == null || !SET.getDeclaringClass().isInstance(part)) return;
        try {
            SET.invoke(part, transform);
        } catch (ReflectiveOperationException ignored) {
        }
    }
}
